import { describe, expect, it } from "vitest";
import { contrastRatio, parseHex, readableTextOn } from "./color";

describe("colour contrast", () => {
  it("reads short and long hex colours", () => {
    expect(parseHex("#fff")).toEqual([255, 255, 255]);
    expect(parseHex("#0F766E")).toEqual([15, 118, 110]);
    expect(parseHex("teal")).toBeNull();
  });

  it("measures contrast like WCAG", () => {
    expect(contrastRatio("#000000", "#FFFFFF")).toBeCloseTo(21, 0);
    expect(contrastRatio("#FFFFFF", "#FFFFFF")).toBeCloseTo(1, 5);
  });

  it("keeps white text on dark brand colours", () => {
    expect(readableTextOn("#0F766E")).toBe("#FFFFFF");
    expect(readableTextOn("#134E4A")).toBe("#FFFFFF");
  });

  it("switches to dark text on light brand colours", () => {
    expect(readableTextOn("#FDE047")).toBe("#111827");
    expect(readableTextOn("#ECFEFF")).toBe("#111827");
  });

  it("allows a lower ratio for large text", () => {
    // A mid green passes with white text for large text but not for body text.
    expect(readableTextOn("#16A34A", 3)).toBe("#FFFFFF");
    expect(readableTextOn("#16A34A")).toBe("#111827");
  });

  it("keeps white text when the colour cannot be read", () => {
    expect(readableTextOn("linear-gradient(red, blue)")).toBe("#FFFFFF");
    expect(readableTextOn(undefined)).toBe("#FFFFFF");
  });
});
