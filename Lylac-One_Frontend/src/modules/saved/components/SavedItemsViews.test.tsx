import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import type { ReactNode } from "react";

const saved = vi.hoisted(() => ({
  products: [{ id: 7, name: "ORS", storeCode: "GREEN", inStock: true }] as { id: number; name: string; storeCode: string; inStock: boolean }[],
}));
vi.mock("@/modules/saved/hooks/useSavedProducts", () => ({
  useSavedProducts: () => ({ products: saved.products, missing: [], loading: false, failed: false, retry: vi.fn() }),
}));
vi.mock("@/modules/store/components/Cards", () => ({
  MedicineCard: ({ medicine, onClick }: { medicine: { name: string }; onClick: () => void }) => (
    <button onClick={onClick}>{medicine.name}</button>
  ),
}));
vi.mock("@/modules/store/services/store.service", () => ({
  getStore: (code: string) => Promise.resolve({ code, name: code === "GREEN" ? "Green Leaf" : "City Care", acceptingOrders: true }),
}));
vi.mock("sonner", () => ({ toast: { success: vi.fn(), info: vi.fn(), error: vi.fn() } }));

import { RecentlyViewedView, WishlistView, groupByPharmacy } from "./SavedItemsViews";

const wrap = (node: ReactNode) =>
  render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>{node}</QueryClientProvider>);

afterEach(() => {
  cleanup();
  saved.products = [{ id: 7, name: "ORS", storeCode: "GREEN", inStock: true }];
});

describe("opening a saved product", () => {
  it("names the pharmacy it came from, so it is read from that pharmacy", () => {
    const open = vi.fn();
    const common = { onBack: () => {}, addToCart: () => {}, cart: [], onOpenMedicine: open };
    wrap(<WishlistView {...common} wishlist={[]} removeFromWishlist={() => {}} />);
    fireEvent.click(screen.getByRole("button", { name: "ORS" }));
    cleanup();
    wrap(<RecentlyViewedView {...common} recentRefs={[]} />);
    fireEvent.click(screen.getByRole("button", { name: "ORS" }));
    expect(open.mock.calls).toEqual([[7, "GREEN"], [7, "GREEN"]]);
  });
});

describe("wishlist by pharmacy (Phase 2a)", () => {
  it("groups the products by their pharmacy in the list's order", () => {
    const groups = groupByPharmacy([
      { id: 1, storeCode: "citycare" },
      { id: 2, storeCode: "GREEN" },
      { id: 3, storeCode: "CITYCARE" },
    ] as never);
    expect(groups.map((g) => [g.storeCode, g.items.map((i) => i.id)])).toEqual([
      ["CITYCARE", [1, 3]],
      ["GREEN", [2]],
    ]);
  });

  it("adds every product of a pharmacy that can go into the cart, and skips what is out of stock or already there", async () => {
    saved.products = [
      { id: 1, name: "Zinc", storeCode: "CITYCARE", inStock: true },
      { id: 2, name: "ORS", storeCode: "CITYCARE", inStock: false },
      { id: 3, name: "Paracetamol", storeCode: "CITYCARE", inStock: true },
    ];
    const addToCart = vi.fn();
    wrap(
      <WishlistView
        onBack={() => {}}
        addToCart={addToCart}
        cart={[{ id: 3, qty: 1 }] as never}
        onOpenMedicine={() => {}}
        wishlist={[]}
        removeFromWishlist={() => {}}
      />,
    );
    expect(await screen.findByRole("heading", { name: "City Care" })).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Add all to cart" }));
    await waitFor(() => expect(addToCart).toHaveBeenCalledTimes(1));
    expect(addToCart.mock.calls[0][0]).toMatchObject({ id: 1 });
  });
});
