import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

const service = vi.hoisted(() => ({ listProducts: vi.fn(), listCategories: vi.fn() }));
const store = vi.hoisted(() => ({ getStore: vi.fn() }));
vi.mock("@/services", () => ({ medicineApi: service, storeApi: store, contentApi: {} }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));

import { SearchView } from "./SearchView";
import { filterProducts } from "../lib/filterProducts";
import type { NormalizedProduct } from "@/modules/medicine/services/medicine.service";

afterEach(() => {
  cleanup();
  window.localStorage.clear();
  window.sessionStorage.clear();
});

const costly = { id: 1, name: "Glucose monitor", price: 1500, mrp: 1500, discount: 0, inStock: true, rx: false,
  brand: "", pack: "", image: null, rating: null, reviews: 0 } as unknown as NormalizedProduct;

const show = (onOpenStore: (slug: string) => void = () => {}) =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <SearchView onBack={() => {}} onAddToCart={() => {}} cart={[]} onOpenMedicine={() => {}} onOpenStore={onOpenStore} />
    </QueryClientProvider>,
  );
const type = (text: string) =>
  fireEvent.change(screen.getByRole("textbox", { name: "Search medicines, brands and stores" }), { target: { value: text } });

describe("marketplace search", () => {
  it("does not hide products priced above the top of the slider", () => {
    const filters = { rx: false, inStock: true, priceRange: [0, 500], discount: 0 };
    expect(filterProducts([costly], filters)).toEqual([costly]);
    expect(filterProducts([costly], { ...filters, priceRange: [0, 400] })).toEqual([]);
  });

  it("searches the viewed pharmacy and opens a pharmacy at its web address", async () => {
    window.sessionStorage.setItem("lylac-viewing-store", "GREEN");
    service.listCategories.mockResolvedValue([]);
    service.listProducts.mockResolvedValue({ products: [costly] });
    store.getStore.mockResolvedValue({ id: "live-DEFAULT", slug: "city-care", code: "DEFAULT", name: "City Care" });
    const onOpenStore = vi.fn();
    show(onOpenStore);
    type("c");
    fireEvent.click(await screen.findByRole("button", { name: /City Care/ }));
    expect(onOpenStore).toHaveBeenCalledWith("city-care");
    // the words go to the API once the typing pauses
    await waitFor(() => expect(service.listProducts).toHaveBeenCalledWith(expect.objectContaining({ store: "GREEN", name: "c", page: 0 })));
  });

  it("says the search failed instead of finding nothing", async () => {
    service.listCategories.mockResolvedValue([]);
    service.listProducts.mockRejectedValue({ status: 500, message: "boom", isNetwork: false });
    store.getStore.mockResolvedValue(null);
    show();
    type("para");
    expect(await screen.findByText("Search is not available right now.")).toBeTruthy();
    expect(screen.queryByText("No medicines found. Try a different search.")).toBeNull();
  });

  it("starts from the address, pages through the API and reports the search for the address (ADR 0050)", async () => {
    service.listCategories.mockResolvedValue([]);
    store.getStore.mockResolvedValue(null);
    service.listProducts.mockImplementation(async ({ page }: { page: number }) => ({
      products: [{ ...costly, id: 100 + page, name: `Item ${page}` }], total: 30, totalPages: 2, page,
    }));
    const changed = vi.fn();
    render(
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <SearchView onBack={() => {}} onAddToCart={() => {}} cart={[]} onOpenMedicine={() => {}} onOpenStore={() => {}}
          initial={{ q: "ors", inStock: false, minPrice: 0, maxPrice: 200, sort: "price_asc" }} onStateChange={changed} />
      </QueryClientProvider>,
    );
    expect(await screen.findByText("Item 0")).toBeTruthy();
    expect(service.listProducts).toHaveBeenCalledWith(expect.objectContaining({
      name: "ors", page: 0, count: 24, maxPrice: 200, sort: "price_asc", inStock: undefined,
    }));
    expect(changed).toHaveBeenCalledWith({ q: "ors", inStock: false, minPrice: 0, maxPrice: 200, sort: "price_asc" });
    expect(screen.getByText("Medicines (30)")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Show more medicines" }));
    expect(await screen.findByText("Item 1")).toBeTruthy();
    expect(service.listProducts).toHaveBeenCalledWith(expect.objectContaining({ name: "ors", page: 1 }));
    expect(screen.queryByRole("button", { name: "Show more medicines" })).toBeNull();
  });
});
