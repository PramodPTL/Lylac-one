import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";

const { add, toastError } = vi.hoisted(() => ({ add: vi.fn(), toastError: vi.fn() }));
vi.mock("sonner", () => ({ toast: { error: toastError } }));
vi.mock("@/modules/cart/hooks/useCart", () => ({
  cart: { add },
  useCart: () => ({
    ready: true, loading: false, error: null, pending: {},
    carts: [{
      code: "c1", store: { code: "CITY", name: "City Care", slug: "city-care", currency: "INR" },
      lines: [{ id: "5", sku: "S5", name: "Dolo 650", image: null, price: 30, displayPrice: null, quantity: 1, subTotal: 30, displaySubTotal: null }],
      subtotal: 30, displaySubtotal: null, total: 30, displayTotal: null, totals: [], promoCode: null, offer: null,
    }],
  }),
}));
vi.mock("@/modules/offers/components/CartOfferBox", () => ({ AppliedOffer: () => null }));

import { LanguageProvider } from "@/i18n/LanguageProvider";
import { createTranslate } from "@/i18n/translate";
import hi from "@/i18n/messages/hi.json";
import type { StoreTheme } from "../lib/storeExperience";
import { failedChangeMessage } from "../lib/cartMessages";
import { StoreMiniCart } from "./StoreMiniCart";

afterEach(cleanup);

describe("mini-cart", () => {
  it("reports a failed change in the shopper's language", async () => {
    const refused = new Error("Only 1 left");
    add.mockRejectedValue(refused);
    render(
      <LanguageProvider language="hi" messages={hi}>
        <StoreMiniCart open onOpenChange={() => {}} storeSlug="city-care" theme={{} as StoreTheme} />
      </LanguageProvider>,
    );
    const t = createTranslate("hi", hi);
    fireEvent.click(screen.getByRole("button", { name: t("One more {name}", { name: "Dolo 650" }) }));
    await waitFor(() => expect(toastError).toHaveBeenCalledWith(failedChangeMessage("Dolo 650", refused, t)));
    expect(toastError).not.toHaveBeenCalledWith(failedChangeMessage("Dolo 650", refused));
  });
});
