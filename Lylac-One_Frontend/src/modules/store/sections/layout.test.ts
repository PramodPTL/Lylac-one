import { describe, expect, it } from "vitest";
import { arrangedLayout, defaultLayout, homeLayout, isArranged, suggestedSearchTerms } from "./layout";
import { audienceAllows, indiaTime, isLive, parseSettings } from "./settings";

const at = (iso: string) => new Date(iso);

describe("defaultLayout", () => {
  it("draws today's page in today's order, with each banner in turn", () => {
    const records = [
      { sectionType: "HERO", displayOrder: 0 },
      { sectionType: "BANNER", title: "First", displayOrder: 1 },
      { sectionType: "OFFER", title: "Ten off", displayOrder: 2 },
      { sectionType: "IMAGE", title: "Second", displayOrder: 3 },
    ];
    expect(defaultLayout(records).map((s) => s.type)).toEqual([
      "HERO", "OFFER_LIST", "BANNER", "BANNER", "CATEGORIES", "PRODUCT_ROW", "CATALOGUE", "BUY_AGAIN", "FEATURES", "STORE_INFO",
    ]);
    expect(defaultLayout(records).filter((s) => s.type === "BANNER").map((s) => s.record?.title)).toEqual(["First", "Second"]);
  });

  it("is used for a store with no sections or only today's types", () => {
    expect(homeLayout([], new Date(), false)).toEqual(defaultLayout([]));
    const old = [{ sectionType: "HERO", configuration: '{"ctaText":"Shop"}' }];
    expect(isArranged(old)).toBe(false);
    expect(homeLayout(old, new Date(), false).map((s) => s.type)).toEqual(defaultLayout(old).map((s) => s.type));
  });
});

describe("arrangedLayout", () => {
  const now = at("2027-01-12T06:00:00Z"); // 11:30 in India

  it("follows the display order across types, ties keeping their saved order", () => {
    const records = [
      { sectionType: "STORE_INFO", displayOrder: 5, configuration: '{"v":1}' },
      { sectionType: "FAQ", displayOrder: 1, configuration: '{"v":1}' },
      { sectionType: "HERO", displayOrder: 0, configuration: '{"v":1}' },
      { sectionType: "BANNER", title: "a", displayOrder: 1, configuration: '{"v":1}' },
    ];
    expect(isArranged(records)).toBe(true);
    expect(arrangedLayout(records, now, false).map((s) => s.type)).toEqual(["HERO", "FAQ", "BANNER", "STORE_INFO"]);
  });

  it("leaves out sections that are off, outside their dates or for the other audience", () => {
    const records = [
      { sectionType: "HERO", displayOrder: 0, configuration: '{"v":1}' },
      { sectionType: "BANNER", title: "off", active: false, displayOrder: 1, configuration: '{"v":1}' },
      { sectionType: "BANNER", title: "later", displayOrder: 2, configuration: '{"v":1,"startsAt":"2027-01-12T12:00"}' },
      { sectionType: "BANNER", title: "over", displayOrder: 3, configuration: '{"v":1,"endsAt":"2027-01-12T11:00"}' },
      { sectionType: "BANNER", title: "guests", displayOrder: 4, configuration: '{"v":1,"audience":"GUEST"}' },
      { sectionType: "BANNER", title: "now", displayOrder: 5, configuration: '{"v":1,"startsAt":"2027-01-12T11:00","endsAt":"2027-01-12T11:30"}' },
    ];
    expect(arrangedLayout(records, now, true).map((s) => s.record?.title ?? s.type)).toEqual(["HERO", "now"]);
    expect(arrangedLayout(records, now, false).map((s) => s.record?.title ?? s.type)).toEqual(["HERO", "guests", "now"]);
  });
});

describe("settings", () => {
  it("treats bad settings as empty, never throwing", () => {
    expect(parseSettings("{not json")).toEqual({});
    expect(parseSettings("[1,2]")).toEqual({});
    expect(parseSettings(null)).toEqual({});
    expect(parseSettings({ v: 1 })).toEqual({ v: 1 });
  });

  it("reads dates as India time and includes the end minute", () => {
    expect(indiaTime("2027-01-10T00:00")?.toISOString()).toBe("2027-01-09T18:30:00.000Z");
    expect(indiaTime("10 Jan")).toBeNull();
    const settings = { endsAt: "2027-01-17T23:59" };
    expect(isLive(settings, at("2027-01-17T18:29:30Z"))).toBe(true); // 23:59:30 in India
    expect(isLive(settings, at("2027-01-17T18:30:00Z"))).toBe(false);
  });

  it("uses the audience as a display choice", () => {
    expect(audienceAllows({}, true)).toBe(true);
    expect(audienceAllows({ audience: "SIGNED_IN" }, false)).toBe(false);
    expect(audienceAllows({ audience: "GUEST" }, false)).toBe(true);
  });
});

describe("suggested search terms (storefront plan §8.5)", () => {
  const now = new Date("2026-12-25T10:00:00Z");
  const record = (sectionType: string, configuration: Record<string, unknown>, extra: Record<string, unknown> = {}) => ({
    sectionType,
    configuration: JSON.stringify({ v: 1, ...configuration }),
    ...extra,
  });

  it("reads an arranged store's live section, trimmed and at most six", () => {
    const terms = ["ORS", "  Cough syrup ", "", "x".repeat(51), "a", "b", "c", "d", "e"];
    expect(suggestedSearchTerms([record("SEARCH_TERMS", { terms })], now, false)).toEqual(["ORS", "Cough syrup", "a", "b", "c", "d"]);
  });

  it("ignores a hidden section and a store that has not arranged its page", () => {
    expect(suggestedSearchTerms([record("SEARCH_TERMS", { terms: ["ORS"] }, { active: false })], now, false)).toEqual([]);
    expect(suggestedSearchTerms([{ sectionType: "SEARCH_TERMS", configuration: JSON.stringify({ terms: ["ORS"] }) }], now, false)).toEqual([]);
  });
});
