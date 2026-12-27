import { describe, expect, it } from "vitest";
import { DEFAULT_SEARCH, parseSearchState, searchApiFilters, searchHref } from "./searchQuery";

const from = (query: string) => {
  const params = new URLSearchParams(query);
  return parseSearchState((key) => params.get(key));
};

describe("marketplace search address", () => {
  it("reads the defaults from an empty address", () => {
    expect(from("view=search")).toEqual(DEFAULT_SEARCH);
  });

  it("reads the words, stock, price range and sort", () => {
    expect(from("q=para&inStock=false&minPrice=20&maxPrice=200&sort=price_asc")).toEqual({
      q: "para", inStock: false, minPrice: 20, maxPrice: 200, sort: "price_asc",
    });
  });

  it("drops values it does not know and an impossible price range", () => {
    expect(from("sort=popular&minPrice=-5&maxPrice=abc")).toEqual(DEFAULT_SEARCH);
    expect(from("minPrice=300&maxPrice=100")).toEqual(DEFAULT_SEARCH);
  });

  it("keeps defaults out of the address, and reads back what it wrote", () => {
    expect(searchHref(DEFAULT_SEARCH)).toBe("/?view=search");
    const state = { q: "ors", inStock: false, minPrice: 10, maxPrice: 90, sort: "newest" as const };
    expect(from(searchHref(state).slice(2))).toEqual(state);
  });

  it("sends no maximum at the top of the slider", () => {
    expect(searchApiFilters(DEFAULT_SEARCH)).toEqual({
      name: undefined, inStock: true, minPrice: undefined, maxPrice: undefined, sort: undefined,
    });
    expect(searchApiFilters({ ...DEFAULT_SEARCH, q: " ors ", maxPrice: 100, sort: "price_desc" }))
      .toEqual({ name: "ors", inStock: true, minPrice: undefined, maxPrice: 100, sort: "price_desc" });
  });
});
