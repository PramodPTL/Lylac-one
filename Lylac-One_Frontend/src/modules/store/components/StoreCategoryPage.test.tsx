import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";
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
vi.mock("./StoreShell", () => ({ useStoreShell: () => ({ store: { code: "CITY", slug: "city-care", name: "City Care" }, theme: {} }) }));
vi.mock("./StoreProductGrid", () => ({ StoreProductGrid: () => null, StorePager: () => null }));

import { StoreCategoryPage } from "./StoreCategoryPage";

afterEach(cleanup);

describe("category page", () => {
  it("names a subcategory", () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <StoreCategoryPage categoryId="2" page={1} />
      </QueryClientProvider>,
    );
    expect(screen.getByRole("heading", { level: 1, name: "Pain relief" })).toBeTruthy();
  });
});
