import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import type { StoreCart } from "@/modules/cart/lib/cartEngine";

const state = { enabled: false, offers: [] as unknown[] };
vi.mock("../hooks/useOffers", () => ({ useStoreOffers: () => ({ ...state, loading: false, error: false }) }));
const applyPromo = vi.fn();
const removePromo = vi.fn(async (...args: unknown[]) => void args);
vi.mock("@/modules/cart/hooks/useCart", () => ({ cart: { applyPromo: (...a: unknown[]) => applyPromo(...a), removePromo: (...a: unknown[]) => removePromo(...a) } }));
vi.mock("sonner", () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

import { AppliedOffer, CartOfferBox } from "./CartOfferBox";
import { OfferCard } from "./OfferCard";

const SAVE10 = { code: "SAVE10", title: "10% off everyday care", kind: "PERCENT" as const, value: 10, minOrder: 100, maxDiscount: 50, endsAt: "2027-01-31T23:59" };
const cart = (extra: Partial<StoreCart> = {}): StoreCart => ({
  code: "c1", store: { code: "CITYCARE", name: "City Care", slug: "city-care", currency: "INR" }, lines: [],
  subtotal: 0, displaySubtotal: null, total: 0, displayTotal: null, totals: [], promoCode: null, offer: null, ...extra,
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
  state.enabled = false;
  state.offers = [];
});

describe("offers in the cart (storefront plan §8.8)", () => {
  it("shows nothing while offers are switched off", () => {
    const { container } = render(<CartOfferBox cart={cart()} />);
    expect(container.innerHTML).toBe("");
  });

  it("applies a typed code and says why one is refused", async () => {
    state.enabled = true;
    state.offers = [SAVE10];
    applyPromo.mockRejectedValueOnce({ status: 400, message: "Add ₹70 more to use this offer.", isNetwork: false, data: { errorCode: "OFFER_MIN_ORDER", message: "Add ₹70 more to use this offer." } });
    render(<CartOfferBox cart={cart()} />);
    fireEvent.change(screen.getByLabelText("Offer code for City Care"), { target: { value: "save10" } });
    fireEvent.click(screen.getByRole("button", { name: "Apply" }));
    expect(await screen.findByRole("alert")).toHaveProperty("textContent", "Add ₹70 more to use this offer.");
    expect(applyPromo).toHaveBeenCalledWith("CITYCARE", "save10");
    // the store's offers carry their own Apply
    fireEvent.click(screen.getByRole("button", { name: "Apply code SAVE10" }));
    await waitFor(() => expect(applyPromo).toHaveBeenCalledWith("CITYCARE", "SAVE10"));
  });

  it("shows the applied code with its saving, or why it no longer works, and removes it", async () => {
    state.enabled = true;
    render(<CartOfferBox cart={cart({ promoCode: "SAVE10", offer: { code: "SAVE10", discount: 12, valid: true } })} />);
    expect(screen.getByRole("status").textContent).toContain("saves you ₹12.00");
    fireEvent.click(screen.getByRole("button", { name: "Remove code SAVE10" }));
    await waitFor(() => expect(removePromo).toHaveBeenCalledWith("CITYCARE"));
    cleanup();
    render(<AppliedOffer cart={cart({ promoCode: "SAVE10", offer: { code: "SAVE10", valid: false, errorCode: "OFFER_ENDED" } })} />);
    expect(screen.getByRole("status").textContent).toContain("This offer has ended. The total is without it.");
  });

  it("draws an offer card with its conditions and a copy button", async () => {
    const writeText = vi.fn(async () => undefined);
    Object.assign(navigator, { clipboard: { writeText } });
    render(<OfferCard offer={SAVE10} showTerms />);
    expect(screen.getByText("On orders of ₹100.00 or more")).toBeTruthy();
    expect(screen.getByText("Up to ₹50.00 off")).toBeTruthy();
    expect(screen.getByText("Ends 31 Jan 2027, 11:59 PM")).toBeTruthy();
    expect(screen.getByText("Not valid on prescription medicines.")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Copy code SAVE10" }));
    await waitFor(() => expect(writeText).toHaveBeenCalledWith("SAVE10"));
    expect(await screen.findByText("Copied")).toBeTruthy();
  });
});
