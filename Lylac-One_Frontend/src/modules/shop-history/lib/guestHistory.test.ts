import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  applyInteraction,
  clear,
  getSnapshot,
  GUEST_HISTORY_KEY,
  parseGuestHistory,
  record,
  removeIfNotNewer,
  subscribe,
} from "./guestHistory";

const NOW = Date.parse("2026-12-20T10:00:00Z");
const MINUTE = 60 * 1000;
const DAY = 24 * 60 * MINUTE;

const stored = () => parseGuestHistory(getSnapshot(), Date.now());
const timeOf = (code: string) => stored().find((entry) => entry.storeCode === code)?.lastInteractionAt;

beforeEach(() => {
  localStorage.clear();
  vi.useFakeTimers();
  vi.setSystemTime(NOW);
});

afterEach(() => {
  vi.useRealTimers();
  vi.restoreAllMocks();
});

describe("guest interactions", () => {
  it("keeps one upper-cased entry per shop, newest first", () => {
    record("citycare", "PRODUCT_VIEW", NOW);
    record("GREENLEAF", "PRODUCT_VIEW", NOW + MINUTE);
    record("CityCare", "ADD_TO_CART", NOW + 2 * MINUTE);
    expect(stored()).toEqual([
      { storeCode: "CITYCARE", lastInteractionAt: NOW + 2 * MINUTE },
      { storeCode: "GREENLEAF", lastInteractionAt: NOW + MINUTE },
    ]);
  });

  it("ignores a view inside the cooldown and applies one after it", () => {
    record("A", "PRODUCT_VIEW", NOW);
    record("A", "PRODUCT_VIEW", NOW + 2 * MINUTE);
    expect(timeOf("A")).toBe(NOW);
    record("A", "PRODUCT_VIEW", NOW + 5 * MINUTE);
    expect(timeOf("A")).toBe(NOW + 5 * MINUTE);
  });

  it.each(["ADD_TO_CART", "ORDER_PLACED"] as const)("applies %s inside the cooldown", (type) => {
    record("A", "PRODUCT_VIEW", NOW);
    record("A", type, NOW + MINUTE);
    expect(timeOf("A")).toBe(NOW + MINUTE);
  });

  it("never moves a time back", () => {
    record("A", "ORDER_PLACED", NOW);
    record("A", "ADD_TO_CART", NOW - MINUTE);
    record("A", "PRODUCT_VIEW", NOW - MINUTE);
    expect(timeOf("A")).toBe(NOW);
  });

  it("keeps the 20 newest shops", () => {
    let entries = parseGuestHistory("", NOW);
    for (let i = 0; i < 21; i++) entries = applyInteraction(entries, `S${i}`, "PRODUCT_VIEW", NOW + i)!;
    expect(entries).toHaveLength(20);
    expect(entries[0].storeCode).toBe("S20");
    expect(entries.map((entry) => entry.storeCode)).not.toContain("S0");
  });

  it("drops entries older than 90 days, corrupt entries and corrupt JSON", () => {
    const raw = JSON.stringify([
      { storeCode: "OLD", lastInteractionAt: NOW - 91 * DAY },
      { storeCode: "RECENT", lastInteractionAt: NOW - 89 * DAY },
      { storeCode: "NOTIME" },
      { lastInteractionAt: NOW },
      null,
      "text",
    ]);
    expect(parseGuestHistory(raw, NOW).map((entry) => entry.storeCode)).toEqual(["RECENT"]);
    expect(parseGuestHistory("{not json", NOW)).toEqual([]);
    expect(parseGuestHistory('{"storeCode":"A"}', NOW)).toEqual([]);
  });

  it("does not throw when storage fails", () => {
    const listener = vi.fn();
    const unsubscribe = subscribe(listener);
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
      throw new Error("quota");
    });
    expect(() => record("A", "PRODUCT_VIEW", NOW)).not.toThrow();
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => {
      throw new Error("blocked");
    });
    expect(() => record("A", "PRODUCT_VIEW", NOW)).not.toThrow();
    expect(() => removeIfNotNewer("A", NOW)).not.toThrow();
    expect(() => clear()).not.toThrow();
    expect(listener).not.toHaveBeenCalled();
    unsubscribe();
  });
});

describe("removeIfNotNewer", () => {
  it("removes a shop not used since, and keeps one used after", () => {
    record("A", "PRODUCT_VIEW", NOW);
    record("B", "PRODUCT_VIEW", NOW + MINUTE);
    removeIfNotNewer("a", NOW);
    removeIfNotNewer("B", NOW);
    expect(stored().map((entry) => entry.storeCode)).toEqual(["B"]);
  });
});

describe("subscribe", () => {
  it("fires on add, update, removal and clear in this tab, but not on a write that changes nothing", () => {
    const listener = vi.fn();
    const unsubscribe = subscribe(listener);
    record("A", "PRODUCT_VIEW", NOW);
    record("A", "ADD_TO_CART", NOW + MINUTE);
    expect(listener).toHaveBeenCalledTimes(2);
    record("A", "PRODUCT_VIEW", NOW + 2 * MINUTE); // cooldown
    removeIfNotNewer("Z", NOW);
    expect(listener).toHaveBeenCalledTimes(2);
    record("B", "PRODUCT_VIEW", NOW);
    removeIfNotNewer("B", NOW);
    clear();
    clear();
    expect(listener).toHaveBeenCalledTimes(5);
    unsubscribe();
    record("C", "PRODUCT_VIEW", NOW);
    expect(listener).toHaveBeenCalledTimes(5);
  });

  it("fires on a change made in another tab, until unsubscribed", () => {
    const listener = vi.fn();
    const unsubscribe = subscribe(listener);
    window.dispatchEvent(new StorageEvent("storage", { key: GUEST_HISTORY_KEY }));
    window.dispatchEvent(new StorageEvent("storage", { key: null }));
    window.dispatchEvent(new StorageEvent("storage", { key: "lylac-theme" }));
    expect(listener).toHaveBeenCalledTimes(2);
    unsubscribe();
    window.dispatchEvent(new StorageEvent("storage", { key: GUEST_HISTORY_KEY }));
    expect(listener).toHaveBeenCalledTimes(2);
  });
});
