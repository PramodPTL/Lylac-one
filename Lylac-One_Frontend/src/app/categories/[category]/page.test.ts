// @vitest-environment node
import { afterEach, describe, expect, it, vi } from "vitest";

const api = vi.hoisted(() => ({ getCategory: vi.fn(), getStore: vi.fn() }));
vi.mock("next/navigation", () => ({
  notFound: () => { throw new Error("not found"); },
  redirect: (url: string) => { throw new Error(`redirect ${url}`); },
}));
vi.mock("@/modules/medicine/services/medicine.service", () => ({ getCategory: api.getCategory }));
vi.mock("@/modules/store/services/store.service", () => ({ getStore: api.getStore }));

import CategoryPage from "./page";

const open = (category: string) => CategoryPage({ params: Promise.resolve({ category }) });

afterEach(() => { vi.resetAllMocks(); });

describe("the address of a category", () => {
  it("leads to the configured store's category page", async () => {
    api.getCategory.mockResolvedValue({ id: 110 });
    api.getStore.mockResolvedValue({ slug: "city-care" });
    await expect(open("110")).rejects.toThrow("redirect /city-care/category/110");
  });

  it("is not found for a category the store does not have, or a word", async () => {
    api.getCategory.mockRejectedValue({ status: 404 });
    api.getStore.mockResolvedValue({ slug: "city-care" });
    await expect(open("999")).rejects.toThrow("not found");
    await expect(open("vitamins")).rejects.toThrow("not found");
    expect(api.getCategory).toHaveBeenCalledTimes(1);
  });
});
