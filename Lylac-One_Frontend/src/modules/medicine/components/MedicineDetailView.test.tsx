import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

const service = vi.hoisted(() => ({ getProduct: vi.fn(), listProducts: vi.fn(), listReviews: vi.fn() }));
vi.mock("@/modules/medicine/services/medicine.service", () => service);
vi.mock("@/services", () => ({ medicineApi: service, storeApi: {}, contentApi: {} }));
const history = vi.hoisted(() => ({ trackShopInteraction: vi.fn() }));
vi.mock("@/modules/shop-history/lib/track", async (actual) => ({ ...(await actual<object>()), ...history }));

import type { CartViewItem } from "@/modules/cart/lib/cartEngine";
import { MedicineDetailView } from "./MedicineDetailView";

afterEach(cleanup);

const product = {
  id: 5, sku: "S5", name: "Paracetamol", brand: "B", manufacturer: "M", image: "/x.png", price: 30, mrp: 30,
  discount: 0, rating: null, reviews: 0, pack: "", composition: "", uses: "", dosage: "", sideEffects: "",
  rx: false, category: "otc", inStock: true,
};

function show(cart: CartViewItem[] = []) {
  service.getProduct.mockResolvedValue(product);
  service.listProducts.mockResolvedValue({ products: [] });
  service.listReviews.mockResolvedValue([]);
  render(
    <QueryClientProvider client={new QueryClient()}>
      <MedicineDetailView
        medicineId="5" storeCode="CITY" cart={cart} wishlist={[]} compare={[]}
        onBack={() => {}} onAddToCart={() => {}} onNavigate={() => {}} onOpenMedicine={() => {}}
        onOpenStore={() => {}} toggleWishlist={() => {}} addToCompare={() => {}}
      />
    </QueryClientProvider>,
  );
}

describe("medicine details", () => {
  it("shows the store's real reviews and no made-up ones or discount", async () => {
    show();
    await screen.findByRole("heading", { level: 1, name: "Paracetamol" });
    const tab = screen.getByRole("tab", { name: "Reviews" });
    fireEvent.mouseDown(tab);
    fireEvent.click(tab);
    expect(await screen.findByText("No reviews yet.")).toBeTruthy();
    expect(screen.queryByText("Priya S.")).toBeNull();
    expect(screen.queryByText("0% OFF")).toBeNull();
    expect(service.listReviews).toHaveBeenCalledWith("5", "CITY");
  });

  it("names both quantity buttons", async () => {
    show([{
      id: "5", sku: "S5", name: "Paracetamol", image: null, price: 30, mrp: 30, qty: 2, isLive: true, storeCode: "CITY", storeName: null,
    }]);
    expect(await screen.findByRole("button", { name: "One less" })).toBeTruthy();
    expect(screen.getByRole("button", { name: /^Increase quantity/ })).toBeTruthy();
  });

  it("records a view of the shop the product was loaded from", async () => {
    history.trackShopInteraction.mockClear();
    show();
    await screen.findByRole("heading", { level: 1, name: "Paracetamol" });
    expect(history.trackShopInteraction.mock.calls).toEqual([["CITY", "PRODUCT_VIEW"]]);
  });
});
