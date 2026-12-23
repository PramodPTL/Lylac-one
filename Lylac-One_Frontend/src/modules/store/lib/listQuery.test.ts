import { describe, expect, it } from "vitest";
import {
  EMPTY_LIST_QUERY,
  hasFilters,
  listQueryHref,
  listQueryParams,
  parseListQuery,
  priceRangeError,
  withListQuery,
} from "./listQuery";

describe("list query in the address", () => {
  it("reads every setting", () => {
    expect(
      parseListQuery({ brand: "7", category: "3", minPrice: "50", maxPrice: "500.5", inStock: "true", sort: "price_desc", page: "2" }),
    ).toEqual({ brand: "7", category: "3", minPrice: 50, maxPrice: 500.5, inStock: true, sort: "price_desc", page: 2 });
  });

  it("drops values that are not valid", () => {
    expect(
      parseListQuery({ brand: "7 or 1=1", category: "x", minPrice: "-5", maxPrice: "abc", inStock: "yes", sort: "popular", page: "0" }),
    ).toEqual(EMPTY_LIST_QUERY);
  });

  it("drops an impossible price range", () => {
    const query = parseListQuery({ minPrice: "500", maxPrice: "50" });
    expect(query.minPrice).toBeNull();
    expect(query.maxPrice).toBeNull();
  });

  it("takes the first of repeated values", () => {
    expect(parseListQuery({ sort: ["newest", "price_asc"] }).sort).toBe("newest");
  });

  it("writes only what is set and keeps other parameters", () => {
    const query = { ...EMPTY_LIST_QUERY, brand: "7", inStock: true, sort: "newest" as const, page: 3 };
    expect(listQueryHref("/city-care/search?q=vit", query)).toBe("/city-care/search?q=vit&brand=7&inStock=true&sort=newest&page=3");
    expect(listQueryHref("/city-care/category/3", EMPTY_LIST_QUERY)).toBe("/city-care/category/3");
  });

  it("round-trips through the address", () => {
    const query = { ...EMPTY_LIST_QUERY, minPrice: 10, maxPrice: 99.5, category: "4" };
    const href = listQueryHref("/s/search?q=a", query);
    const params = Object.fromEntries(new URLSearchParams(href.split("?")[1]));
    expect(parseListQuery(params)).toEqual(query);
  });
});

describe("changing the list", () => {
  it("goes back to the first page when a filter or the sort changes", () => {
    const onPage3 = { ...EMPTY_LIST_QUERY, page: 3 };
    expect(withListQuery(onPage3, { brand: "2" }).page).toBe(1);
    expect(withListQuery(onPage3, { sort: "price_asc" }).page).toBe(1);
    expect(withListQuery(onPage3, { page: 4 }).page).toBe(4);
  });

  it("knows when a filter is set", () => {
    expect(hasFilters(EMPTY_LIST_QUERY)).toBe(false);
    expect(hasFilters({ ...EMPTY_LIST_QUERY, sort: "newest" })).toBe(false);
    expect(hasFilters({ ...EMPTY_LIST_QUERY, inStock: true })).toBe(true);
  });

  it("checks a typed price range", () => {
    expect(priceRangeError("", "")).toBeNull();
    expect(priceRangeError("10", "20")).toBeNull();
    expect(priceRangeError("-1", "")).not.toBeNull();
    expect(priceRangeError("30", "20")).not.toBeNull();
    expect(priceRangeError("abc", "")).not.toBeNull();
  });

  it("maps to the API parameters with pages from 0", () => {
    expect(listQueryParams({ ...EMPTY_LIST_QUERY, brand: "7", inStock: true, sort: "price_asc", page: 2 })).toEqual({
      manufacturer: "7",
      category: undefined,
      minPrice: undefined,
      maxPrice: undefined,
      inStock: true,
      sort: "price_asc",
      page: 1,
    });
  });
});
