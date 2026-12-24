import { describe, expect, it } from "vitest";
import { addToStoreCompare, compareRows, removeFromCompare, startComparison, storeEntries, type ComparedProduct } from "./compare";

const product = (over: Partial<ComparedProduct>): ComparedProduct => ({
  id: 1,
  name: "A",
  brand: "Acme",
  pack: "",
  price: 30,
  mrp: 30,
  discount: 0,
  inStock: true,
  rx: false,
  drugSchedule: null,
  composition: "",
  rating: null,
  reviews: 0,
  ...over,
});

describe("store compare list", () => {
  it("adds up to 4 products of one store", () => {
    let refs = startComparison(1, "CITYCARE");
    for (const id of [2, 3, 4]) refs = addToStoreCompare(refs, id, "CITYCARE").refs;
    expect(refs).toHaveLength(4);
    expect(addToStoreCompare(refs, 5, "CITYCARE").outcome).toBe("full");
    expect(addToStoreCompare(refs, 2, "citycare").outcome).toBe("already");
  });

  it("never mixes pharmacies: another store's product asks for a new comparison", () => {
    const refs = startComparison(1, "CITYCARE");
    const result = addToStoreCompare(refs, 201, "GREENLEAF");
    expect(result).toEqual({ refs, outcome: "other-store" });
    expect(storeEntries([...refs, { id: 9, storeCode: "GREENLEAF" }], "CITYCARE")).toEqual(refs);
    expect(removeFromCompare(refs, 1, "CITYCARE")).toEqual([]);
  });
});

describe("compareRows", () => {
  it("shows real values only and marks rows that differ", () => {
    const rows = compareRows([
      product({ id: 1, price: 30, drugSchedule: "H" }),
      product({ id: 2, price: 45, mrp: 50, discount: 10, rx: true, inStock: false }),
    ]);
    expect(rows.map((row) => row.label)).toEqual([
      "Brand",
      "Price",
      "MRP",
      "Discount",
      "Availability",
      "Prescription needed",
      "Drug schedule",
    ]);
    expect(rows.find((row) => row.label === "Brand")?.differs).toBe(false);
    expect(rows.find((row) => row.label === "Price")).toEqual({ label: "Price", values: ["₹30", "₹45"], differs: true });
    expect(rows.find((row) => row.label === "Drug schedule")?.values).toEqual(["Schedule H", ""]);
  });
});

describe("prescription row", () => {
  it("matches the product page: Yes, No when the pharmacy saved it, otherwise no claim", () => {
    const rows = compareRows([
      product({ id: 1, rx: true, pharmacySaved: true }),
      product({ id: 2, rx: false, pharmacySaved: true }),
      product({ id: 3, rx: false }),
    ]);
    expect(rows.find((row) => row.label === "Prescription needed")?.values).toEqual(["Yes", "No", "Not marked"]);
  });
});
