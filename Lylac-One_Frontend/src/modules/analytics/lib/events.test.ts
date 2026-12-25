import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { BATCH, flushEvents, resetAnalytics, setAnalyticsEnabled, track } from "./events";

const sent: { url: string; body: { events: unknown[] }; init: RequestInit }[] = [];

beforeEach(() => {
  vi.useFakeTimers();
  vi.stubGlobal("fetch", vi.fn(async (url: string, init: RequestInit) => {
    sent.push({ url, body: JSON.parse(String(init.body)), init });
    return new Response(null, { status: 202 });
  }));
});

afterEach(() => {
  resetAnalytics();
  sent.length = 0;
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("storefront counters (storefront plan R6)", () => {
  it("sends nothing while analytics are off", () => {
    setAnalyticsEnabled(false);
    track("CITYCARE", "CHECKOUT_STARTED");
    vi.advanceTimersByTime(10_000);
    flushEvents();
    expect(sent).toHaveLength(0);
  });

  it("waits, then sends one batch per store with only the event and its target", () => {
    setAnalyticsEnabled(true);
    track("CITYCARE", "PRODUCT_VIEW", 101);
    track("CITYCARE", "SEARCH", "paracetamol");
    track("SUNRISE", "CHECKOUT_STARTED");
    expect(sent).toHaveLength(0);
    vi.advanceTimersByTime(5000);
    expect(sent.map((s) => s.url)).toEqual([
      "http://localhost:8080/api/v1/store/events?store=CITYCARE",
      "http://localhost:8080/api/v1/store/events?store=SUNRISE",
    ]);
    expect(sent[0].body).toEqual({ events: [{ event: "PRODUCT_VIEW", target: "101" }, { event: "SEARCH", target: "paracetamol" }] });
    expect(sent[1].body).toEqual({ events: [{ event: "CHECKOUT_STARTED" }] });
    expect(sent[0].init.credentials).toBe("omit");
  });

  it("sends at once when 20 are waiting, and a failed send changes nothing", () => {
    setAnalyticsEnabled(true);
    vi.stubGlobal("fetch", vi.fn(async (url: string, init: RequestInit) => {
      sent.push({ url, body: JSON.parse(String(init.body)), init });
      throw new Error("offline");
    }));
    for (let i = 0; i < BATCH; i++) track("CITYCARE", "SECTION_SEEN", "12");
    expect(sent).toHaveLength(1);
    expect(sent[0].body.events).toHaveLength(BATCH);
    expect(() => track("CITYCARE", "SECTION_SEEN", "12")).not.toThrow();
  });

  it("keeps events from before the server answered, and sends them only if the switch is on", () => {
    track("CITYCARE", "PRODUCT_VIEW", 101);
    vi.advanceTimersByTime(5000);
    expect(sent).toHaveLength(0);
    setAnalyticsEnabled(true);
    vi.advanceTimersByTime(5000);
    expect(sent[0].body).toEqual({ events: [{ event: "PRODUCT_VIEW", target: "101" }] });
    resetAnalytics();
    sent.length = 0;
    track("CITYCARE", "PRODUCT_VIEW", 101);
    setAnalyticsEnabled(false);
    vi.advanceTimersByTime(5000);
    expect(sent).toHaveLength(0);
  });

  it("drops waiting events when analytics are switched off", () => {
    setAnalyticsEnabled(true);
    track("CITYCARE", "CHECKOUT_STARTED");
    setAnalyticsEnabled(false);
    vi.advanceTimersByTime(5000);
    expect(sent).toHaveLength(0);
  });
});
