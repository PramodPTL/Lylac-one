import { describe, expect, it } from "vitest";
import { nextSeen, readSeen, unseenCount } from "./unseen";

describe("unseen order updates", () => {
  it("counts updates newer than the newest one seen", () => {
    const events = [{ id: 30 }, { id: 21 }, { id: 9 }];
    expect(unseenCount(events, 0)).toBe(3);
    expect(unseenCount(events, 21)).toBe(1);
    expect(unseenCount(events, 30)).toBe(0);
  });

  it("remembers the newest id and never goes back", () => {
    expect(nextSeen([{ id: 30 }, { id: 9 }], 12)).toBe(30);
    expect(nextSeen([{ id: 9 }], 30)).toBe(30);
    expect(nextSeen([], 5)).toBe(5);
  });

  it("reads a missing or broken value as nothing seen", () => {
    expect(readSeen(null)).toBe(0);
    expect(readSeen("abc")).toBe(0);
    expect(readSeen("42")).toBe(42);
  });
});
