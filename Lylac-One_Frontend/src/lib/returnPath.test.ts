import { describe, expect, it } from "vitest";
import { safeReturnPath } from "./returnPath";

describe("safeReturnPath", () => {
  it("keeps a page of this site", () => {
    expect(safeReturnPath("/checkout")).toBe("/checkout");
    expect(safeReturnPath("/city-care/checkout")).toBe("/city-care/checkout");
  });

  it("refuses anything that could leave the site", () => {
    for (const value of ["https://evil.test", "//evil.test", "/\\evil.test", "/\t/evil.test", "javascript:alert(1)", "", null]) {
      expect(safeReturnPath(value)).toBeNull();
    }
  });
});
