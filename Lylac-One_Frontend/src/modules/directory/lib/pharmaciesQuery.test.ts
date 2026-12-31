import { describe, expect, it } from "vitest";
import { cityFromSlug, citySlug, parsePharmaciesQuery, pharmaciesHref } from "./pharmaciesQuery";

describe("the addresses of the pharmacy directory", () => {
  it("name a city in small letters, in any script", () => {
    expect(citySlug("Sri Ganganagar")).toBe("sri-ganganagar");
    expect(citySlug(" Jodhpur (Raj.) ")).toBe("jodhpur-raj");
    expect(pharmaciesHref("जोधपुर")).toBe(`/pharmacies/${encodeURIComponent("जोधपुर")}`);
  });

  it("find the city again, and refuse one without a listed pharmacy", () => {
    const cities = [{ name: "Jodhpur" }, { name: "जोधपुर" }];
    expect(cityFromSlug(cities, "jodhpur")).toBe(cities[0]);
    expect(cityFromSlug(cities, "JODHPUR")).toBe(cities[0]);
    expect(cityFromSlug(cities, encodeURIComponent("जोधपुर"))).toBe(cities[1]);
    expect(cityFromSlug(cities, "pune")).toBeNull();
    expect(cityFromSlug(cities, "%E0%A4%A")).toBeNull();
  });

  it("keep the search and the page", () => {
    expect(pharmaciesHref(null)).toBe("/pharmacies");
    expect(pharmaciesHref("Jodhpur", { q: "care", page: 2 })).toBe("/pharmacies/jodhpur?q=care&page=2");
    expect(parsePharmaciesQuery({ q: "  care ", page: "2" })).toEqual({ q: "care", page: 2 });
    expect(parsePharmaciesQuery({ q: ["a", "b"], page: "-1" })).toEqual({ q: "a", page: 1 });
    expect(parsePharmaciesQuery({ q: "x".repeat(500) }).q).toHaveLength(100);
  });
});
