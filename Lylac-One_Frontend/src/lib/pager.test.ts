import { describe, expect, it } from "vitest";
import { pagerItems } from "./pager";

describe("pagerItems", () => {
  it("shows nothing for a single page", () => {
    expect(pagerItems(1, 0)).toEqual([]);
    expect(pagerItems(1, 1)).toEqual([]);
  });

  it("shows every page when there are few", () => {
    expect(pagerItems(2, 4)).toEqual([1, 2, 3, 4]);
  });

  it("keeps the first, the last and the pages around the current one", () => {
    expect(pagerItems(6, 20)).toEqual([1, "gap", 5, 6, 7, "gap", 20]);
    expect(pagerItems(1, 20)).toEqual([1, 2, "gap", 20]);
    expect(pagerItems(20, 20)).toEqual([1, "gap", 19, 20]);
  });

  it("fills a gap of one page with that page", () => {
    expect(pagerItems(4, 10)).toEqual([1, 2, 3, 4, 5, "gap", 10]);
  });

  it("treats a page past the end as the last page", () => {
    expect(pagerItems(99, 5)).toEqual([1, "gap", 4, 5]);
  });
});
