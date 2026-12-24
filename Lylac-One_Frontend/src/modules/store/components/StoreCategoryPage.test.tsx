import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

vi.mock("@/modules/medicine/services/medicine.service", () => ({
  listProducts: vi.fn(async () => ({ products: [], total: 0, totalPages: 1, page: 0 })),
}));
vi.mock("@/shared/hooks/useCatalog", () => ({
  useCategories: () => ({
    data: [{ id: 1, name: "Medicines", children: [{ id: 2, code: "PAIN", description: { name: "Pain relief" } }] }],
  }),
  useManufacturers: () => ({ data: [] }),
}));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock("./StoreShell", () => ({ useStoreShell: () => ({ store: { code: "CITY", slug: "city-care", name: "City Care" }, theme: {} }) }));
vi.mock("./StoreProductGrid", () => ({ StoreProductGrid: () => null, StorePager: () => null }));

import { StoreCategoryPage } from "./StoreCategoryPage";
import { listProducts } from "@/modules/medicine/services/medicine.service";
import { EMPTY_LIST_QUERY } from "../lib/listQuery";

afterEach(cleanup);

describe("category page", () => {
  it("names a subcategory", () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <StoreCategoryPage categoryId="2" />
      </QueryClientProvider>,
    );
    expect(screen.getByRole("heading", { level: 1, name: "Pain relief" })).toBeTruthy();
  });

  it("asks the API for the filters, sort and page in the address", async () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <StoreCategoryPage
          categoryId="2"
          query={{ ...EMPTY_LIST_QUERY, brand: "7", minPrice: 50, maxPrice: 500, inStock: true, sort: "price_asc", page: 2, category: "9" }}
        />
      </QueryClientProvider>,
    );
    await waitFor(() => expect(listProducts).toHaveBeenCalled());
    expect(vi.mocked(listProducts).mock.calls.at(-1)?.[0]).toMatchObject({
      store: "CITY",
      category: "2",
      manufacturer: "7",
      minPrice: 50,
      maxPrice: 500,
      inStock: true,
      sort: "price_asc",
      page: 1,
    });
    expect(screen.getByRole("combobox", { name: "Sort" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "Remove filter In stock" })).toBeTruthy();
  });
});
