import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";

const cart = vi.hoisted(() => ({ pending: {} as Record<string, number> }));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock("../hooks/useCart", () => ({
  cart: {},
  useCart: () => ({
    ready: true, loading: false, error: null, pending: cart.pending,
    carts: [{
      code: "c1", store: { code: "CITY", name: "City Care", slug: "city-care", currency: "INR" },
      lines: [{ id: "5", sku: "S5", name: "Dolo 650", image: null, price: 30, displayPrice: null, quantity: 1, subTotal: 30, displaySubTotal: null }],
      subtotal: 30, displaySubtotal: null, total: 30, displayTotal: null, totals: [], promoCode: null, offer: null,
    }],
  }),
}));
vi.mock("@/modules/saved/hooks/useAccountLists", () => ({ useSavedForLater: () => ({ refs: [] }) }));
vi.mock("@/modules/saved/hooks/useSavedProducts", () => ({ useSavedProducts: () => ({ products: [], missing: [] }) }));
vi.mock("@/modules/offers/components/CartOfferBox", () => ({ CartOfferBox: () => null }));

import { SharedCartPage } from "./SharedCartPage";

afterEach(() => {
  cleanup();
  cart.pending = {};
});

describe("the way from the cart to checkout", () => {
  it("is a link once the cart is saved", () => {
    render(<SharedCartPage continueHref="/" checkoutHref="/city-care/checkout" />);
    for (const name of ["Go to checkout", "Checkout"]) {
      expect(screen.getByRole("link", { name }).getAttribute("href")).toBe("/city-care/checkout");
    }
  });

  it("cannot be opened while a quantity is being saved", () => {
    cart.pending = { "CITY|5": 2 };
    render(<SharedCartPage continueHref="/" checkoutHref="/city-care/checkout" />);
    for (const name of ["Go to checkout", "Checkout"]) {
      expect(screen.queryByRole("link", { name })).toBeNull();
      expect((screen.getByRole("button", { name }) as HTMLButtonElement).disabled).toBe(true);
    }
  });
});
