import { describe, expect, it } from "vitest";
import { highlightParts, moveActive, recentSearchesKey, rememberSearch, readRecentSearches, suggestionList } from "./storeSearch";

describe("store header search (Phase 1, 1.1)", () => {
  it("keeps recent searches under a key of their own for each store", () => {
    expect(recentSearchesKey("citycare")).toBe("lylac-recent-searches:CITYCARE");
    expect(recentSearchesKey("GREENLEAF")).not.toBe(recentSearchesKey("CITYCARE"));
  });

  it("remembers the last 6 terms of a store, newest first, each once", () => {
    let list: string[] = [];
    for (const term of ["para", "zinc", "Para", "ors", "vit", "cough", "iron", "b12"]) list = rememberSearch(list, term);
    expect(list).toEqual(["b12", "iron", "cough", "vit", "ors", "Para"]);
    expect(readRecentSearches("not a list")).toEqual([]);
  });

  it("shows at most 6 suggestions, each once", () => {
    expect(suggestionList([" Paracetamol 500 ", "paracetamol 500", "Paracetamol syrup", 3, null, "", "a", "b", "c", "d", "e"])).toEqual([
      "Paracetamol 500",
      "Paracetamol syrup",
      "a",
      "b",
      "c",
      "d",
    ]);
    expect(suggestionList(undefined)).toEqual([]);
  });

  it("splits a name around every match of the typed text, ignoring case", () => {
    expect(highlightParts("Para Paracetamol", "para")).toEqual([
      { text: "Para", match: true },
      { text: " ", match: false },
      { text: "Para", match: true },
      { text: "cetamol", match: false },
    ]);
    expect(highlightParts("Zinc", "")).toEqual([{ text: "Zinc", match: false }]);
    // Typed markup is matched as plain text, never interpreted.
    expect(highlightParts("50% <b>off</b>", "<b>")).toEqual([
      { text: "50% ", match: false },
      { text: "<b>", match: true },
      { text: "off</b>", match: false },
    ]);
  });

  it("moves the active option with the arrow keys and wraps around", () => {
    expect(moveActive(-1, 3, "ArrowDown")).toBe(0);
    expect(moveActive(2, 3, "ArrowDown")).toBe(0);
    expect(moveActive(0, 3, "ArrowUp")).toBe(2);
    expect(moveActive(-1, 3, "ArrowUp")).toBe(2);
    expect(moveActive(0, 0, "ArrowDown")).toBe(-1);
  });
});
