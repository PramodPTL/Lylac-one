import { describe, expect, it } from "vitest";
import { parsePharmacyListQuery, pharmacyListHref } from "./pharmacyListQuery";

const from = (query: string) => {
  const params = new URLSearchParams(query);
  return parsePharmacyListQuery((key) => params.get(key));
};

describe("nearby pharmacies address", () => {
  it("reads the search and the order, nearest first by default", () => {
    expect(from("view=all-pharmacies")).toEqual({ q: "", sort: "distance" });
    expect(from("q=%20city%20&sort=name")).toEqual({ q: "city", sort: "name" });
    expect(from("sort=rating")).toEqual({ q: "", sort: "distance" });
  });

  it("writes only what differs from the defaults", () => {
    expect(pharmacyListHref({ q: "", sort: "distance" })).toBe("/?view=all-pharmacies");
    expect(pharmacyListHref({ q: "city care", sort: "name" })).toBe("/?view=all-pharmacies&q=city+care&sort=name");
  });
});
