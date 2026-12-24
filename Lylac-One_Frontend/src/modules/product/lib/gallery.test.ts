import { describe, expect, it } from "vitest";
import { galleryIndex, swipeDirection } from "./gallery";

describe("gallery", () => {
  it("wraps at both ends", () => {
    expect(galleryIndex(0, -1, 3)).toBe(2);
    expect(galleryIndex(2, 1, 3)).toBe(0);
    expect(galleryIndex(1, 1, 3)).toBe(2);
    expect(galleryIndex(0, 1, 0)).toBe(0);
  });

  it("reads a swipe left as next and a short move as nothing", () => {
    expect(swipeDirection(200, 100)).toBe(1);
    expect(swipeDirection(100, 200)).toBe(-1);
    expect(swipeDirection(100, 120)).toBe(0);
  });
});
