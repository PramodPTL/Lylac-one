import { describe, expect, it } from "vitest";
import {
  addRecent,
  addToCompareList,
  hasProduct,
  readRefs,
  removeProduct,
  savedIds,
  toRef,
  toggleProduct,
} from "./savedItems";

describe("saved items", () => {
  it("reads old bare ids and new references, dropping junk and duplicates", () => {
    expect(readRefs(["12", 7, { id: 9, storeCode: "OTHER" }, { id: "12" }, null, "", { x: 1 }])).toEqual([
      { id: "12", storeCode: null },
      { id: 7, storeCode: null },
      { id: 9, storeCode: "OTHER" },
    ]);
    expect(readRefs("not a list")).toEqual([]);
  });

  it("toggles by id whatever its type", () => {
    const once = toggleProduct([], { id: 5, storeCode: "DEFAULT" });
    expect(hasProduct(once, "5")).toBe(true);
    expect(toggleProduct(once, { id: "5", storeCode: null })).toEqual([]);
    expect(savedIds(once)).toEqual([5]);
    expect(removeProduct(once, 5)).toEqual([]);
  });

  it("keeps the most recent first and caps the list", () => {
    let refs = [] as ReturnType<typeof readRefs>;
    for (let i = 1; i <= 4; i++) refs = addRecent(refs, { id: i, storeCode: null }, 3);
    refs = addRecent(refs, { id: 3, storeCode: "B" }, 3);
    expect(refs).toEqual([
      { id: 3, storeCode: "B" },
      { id: 4, storeCode: null },
      { id: 2, storeCode: null },
    ]);
  });

  it("keeps the newest of each store, so one store's browsing does not push out another's (Phase 2a)", () => {
    let refs = [] as ReturnType<typeof readRefs>;
    refs = addRecent(refs, { id: "a1", storeCode: "A" }, 100, 2);
    for (let i = 1; i <= 5; i++) refs = addRecent(refs, { id: `b${i}`, storeCode: "B" }, 100, 2);
    expect(refs).toEqual([
      { id: "b5", storeCode: "B" },
      { id: "b4", storeCode: "B" },
      { id: "a1", storeCode: "A" },
    ]);
  });

  it("compares at most four products", () => {
    let refs = [] as ReturnType<typeof readRefs>;
    for (let i = 1; i <= 4; i++) refs = addToCompareList(refs, { id: i, storeCode: null }).refs;
    expect(addToCompareList(refs, { id: 5, storeCode: null }).outcome).toBe("full");
    expect(addToCompareList(refs, { id: 2, storeCode: null }).outcome).toBe("already");
  });

  it("takes the product's own store before the page's", () => {
    expect(toRef({ id: 3, storeCode: "A" }, "B")).toEqual({ id: 3, storeCode: "A" });
    expect(toRef({ id: 3 }, "B")).toEqual({ id: 3, storeCode: "B" });
    expect(toRef(4, null)).toEqual({ id: 4, storeCode: null });
    expect(toRef({ id: null }, "B")).toBeNull();
  });
});
