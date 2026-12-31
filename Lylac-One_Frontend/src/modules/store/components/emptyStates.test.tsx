import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import type { ReactElement } from "react";

// The buttons of empty store pages move inside the app: a full reload would drop the shell.
const push = vi.hoisted(() => vi.fn());
vi.mock("next/navigation", () => ({ useRouter: () => ({ push }) }));
vi.mock("@/modules/medicine/services/medicine.service", () => ({
  listProducts: vi.fn(async () => ({ products: [], total: 0, totalPages: 1, page: 0 })),
  getProduct: vi.fn(async () => null),
  getRelated: vi.fn(async () => []),
}));
vi.mock("@/shared/hooks/useCatalog", () => ({ useCategories: () => ({ data: [] }), useManufacturers: () => ({ data: [] }) }));
vi.mock("@/modules/offers/hooks/useOffers", () => ({ useStorefrontFeatures: () => ({ reviews: false }) }));
vi.mock("@/modules/reviews/hooks/useReviews", () => ({ useProductReviewPages: () => ({}) }));
vi.mock("@/modules/product/hooks/useStoreCompare", () => ({ useStoreCompare: () => ({}) }));
vi.mock("@/modules/analytics/lib/events", () => ({ track: vi.fn() }));
vi.mock("./StoreShell", () => ({
  useStoreShell: () => ({ store: { code: "CITY", slug: "city-care", name: "City Care" }, theme: {}, brand: {}, wishlist: [] }),
}));
vi.mock("./FilterBar", () => ({ FilterBar: () => null }));

import { EMPTY_LIST_QUERY } from "../lib/listQuery";
import { StoreCategoryPage } from "./StoreCategoryPage";
import { StoreProductPage } from "./StoreProductPage";
import { StoreSearchPage } from "./StoreSearchPage";

afterEach(() => {
  cleanup();
  push.mockClear();
});

async function press(page: ReactElement, name: string) {
  render(<QueryClientProvider client={new QueryClient()}>{page}</QueryClientProvider>);
  fireEvent.click(await screen.findByRole("button", { name }));
  return push.mock.calls;
}

describe("empty store pages", () => {
  const filtered = { ...EMPTY_LIST_QUERY, inStock: true };

  it("go back to the store from an empty category", async () => {
    expect(await press(<StoreCategoryPage categoryId="2" />, "Back to City Care")).toEqual([["/city-care"]]);
  });

  it("clear the filters of a category", async () => {
    expect(await press(<StoreCategoryPage categoryId="2" query={filtered} />, "Clear filters"))
      .toEqual([["/city-care/category/2"]]);
  });

  it("clear the filters of a search and keep its words", async () => {
    expect(await press(<StoreSearchPage query="dolo" list={filtered} />, "Clear filters"))
      .toEqual([["/city-care/search?q=dolo"]]);
  });

  it("go back to the store from a product it does not list", async () => {
    expect(await press(<StoreProductPage segment="gone" />, "Back to City Care")).toEqual([["/city-care"]]);
  });
});
