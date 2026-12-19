import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";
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
    expect(service.listProducts).toHaveBeenCalledWith(expect.objectContaining({ store: "GREEN", name: "c" }));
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
});
