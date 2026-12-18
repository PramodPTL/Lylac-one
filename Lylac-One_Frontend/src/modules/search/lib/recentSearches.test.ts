import { describe, expect, it } from "vitest";
import { readRecentSearches, rememberSearch, RECENT_SEARCH_MAX } from "./recentSearches";

describe("recent searches", () => {
  it("puts the newest search first, once, ignoring case and extra spaces", () => {
    expect(rememberSearch(["dolo", "crocin"], "  Crocin ")).toEqual(["Crocin", "dolo"]);
    expect(rememberSearch(["a"], "vitamin   c")).toEqual(["vitamin c", "a"]);
  });

  it("ignores empty terms and keeps at most the limit", () => {
    expect(rememberSearch(["a"], "   ")).toEqual(["a"]);
    const many = Array.from({ length: 10 }, (_, i) => `t${i}`);
    expect(rememberSearch(many, "new")).toHaveLength(RECENT_SEARCH_MAX);
  });

  it("drops stored junk", () => {
    expect(readRecentSearches("x")).toEqual([]);
    expect(readRecentSearches(["ok", 3, null, " "])).toEqual(["ok"]);
  });
});
