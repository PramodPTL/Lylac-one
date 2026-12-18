import { describe, expect, it } from "vitest";
import { isScreenAvailable, PREVIEW_SCREENS } from "./previewScreens";

describe("isScreenAvailable", () => {
  it("hides screens with invented data unless the preview flag is on", () => {
    for (const name of [
      "wallet",
      "loyalty",
      "upload",
      "edit-profile",
      "notifications",
    ]) {
      expect(PREVIEW_SCREENS.has(name)).toBe(true);
      expect(isScreenAvailable(name, false)).toBe(false);
      expect(isScreenAvailable(name, true)).toBe(true);
    }
  });

  it("keeps the screens backed by the API", () => {
    for (const name of [
      "orders",
      "tracking",
      "wishlist",
      "compare",
      "recently-viewed",
      "settings",
      "cart",
      "addresses",
    ]) {
      expect(isScreenAvailable(name, false)).toBe(true);
    }
  });

  it("treats a missing name as unavailable", () => {
    expect(isScreenAvailable(undefined, false)).toBe(false);
  });
});
