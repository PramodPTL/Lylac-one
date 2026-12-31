import { describe, expect, it } from "vitest";
import { replacedScreenPath } from "./oldScreens";

const at = (query: string, preview = false) => replacedScreenPath(new URLSearchParams(query), preview);

describe("replaced screens", () => {
  it("lead to the new pages", () => {
    expect(at("view=profile-sub&id=about")).toBe("/about");
    expect(at("view=profile-sub&id=terms")).toBe("/legal/terms");
    expect(at("view=profile-sub&id=privacy-policy")).toBe("/legal/privacy");
  });

  it("leave every other screen alone", () => {
    for (const query of ["", "view=about", "view=profile-sub", "view=profile-sub&id=addresses", "view=profile-sub&id=constructor"]) {
      expect(at(query)).toBeNull();
    }
  });

  it("stay open for design work", () => {
    expect(at("view=profile-sub&id=about", true)).toBeNull();
  });
});
