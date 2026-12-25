import { beforeEach, describe, expect, it, vi } from "vitest";

const get = vi.fn();
vi.mock("@/lib/api", () => ({ default: { get: (...args: unknown[]) => get(...args) }, fixImageUrl: (url?: string | null) => url ?? null }));

import { listFeatured, normalizeProduct } from "@/modules/medicine/services/medicine.service";
import { addRecent, readRefs, recordRecent, RECENT_KEY } from "@/modules/saved/lib/savedItems";
import { listHref } from "./BrandFilter";
import { brandFromParam } from "./storePaging";

beforeEach(() => get.mockReset());

describe("featured products", () => {
  it("asks for the promotable products of this store's featured group (S1) and drops hidden ones", async () => {
    get.mockResolvedValue({ data: { products: [{ id: 1, available: true }, { id: 2, available: false }] } });
    const products = await listFeatured("CITYCARE");
    expect(get).toHaveBeenCalledWith("/api/v1/products/group/FEATURED_ITEM", { params: { store: "CITYCARE", promotable: true } });
    expect(products.map((product) => product.id)).toEqual([1]);
  });
});

describe("product pictures", () => {
  it("lists each picture once, the main one first", () => {
    const product = normalizeProduct({ id: 1, image: { imageUrl: "/a.jpg" }, images: [{ imageUrl: "/b.jpg" }, { imageUrl: "/a.jpg" }] });
    expect(product?.images).toEqual(["/a.jpg", "/b.jpg"]);
  });
});

describe("brand and page in the address", () => {
  it("builds and reads them", () => {
    expect(listHref("/city-care/search?q=vit", "7", 2)).toBe("/city-care/search?q=vit&brand=7&page=2");
    expect(listHref("/city-care/category/3", "", 1)).toBe("/city-care/category/3");
    expect(brandFromParam("7")).toBe("7");
    expect(brandFromParam("7 or 1=1")).toBe("");
  });
});

describe("recently viewed", () => {
  it("adds to what is stored instead of replacing it", () => {
    window.localStorage.setItem(RECENT_KEY, JSON.stringify(addRecent([], { id: 1, storeCode: "A" })));
    recordRecent({ id: 2, storeCode: "B" });
    expect(readRefs(JSON.parse(window.localStorage.getItem(RECENT_KEY)!))).toEqual([
      { id: 2, storeCode: "B" },
      { id: 1, storeCode: "A" },
    ]);
  });
});
