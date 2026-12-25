import { afterEach, describe, expect, it, vi } from "vitest";

const get = vi.fn();
const del = vi.fn();
vi.mock("@/lib/api", () => ({ default: { get: (...a: unknown[]) => get(...a), delete: (...a: unknown[]) => del(...a) } }));

import { getStorefrontFeatures, listStoreOffers, removePromo, toFeatures } from "./offers.service";

afterEach(() => vi.clearAllMocks());

describe("offers service", () => {
  it("counts only a literal true as on, and anything unreadable as off", async () => {
    expect(toFeatures({ offers: true, reviews: "true" })).toEqual({ offers: true, reviews: false, articles: false, analytics: false });
    get.mockRejectedValueOnce(new Error("down"));
    expect(await getStorefrontFeatures()).toEqual({ offers: false, reviews: false, articles: false, analytics: false });
  });

  it("asks for the store's live offers and removes a cart's code", async () => {
    get.mockResolvedValueOnce({ data: [{ code: "SAVE10" }] });
    expect(await listStoreOffers("CITYCARE")).toEqual([{ code: "SAVE10" }]);
    expect(get).toHaveBeenCalledWith("/api/v1/store/offers", { params: { store: "CITYCARE" } });
    del.mockResolvedValueOnce({ data: { code: "c1" } });
    await removePromo({ base: "/api/v1/auth/cart", code: "c 1", store: "CITYCARE" });
    expect(del).toHaveBeenCalledWith("/api/v1/auth/cart/c%201/promo", { params: { store: "CITYCARE" } });
  });
});
