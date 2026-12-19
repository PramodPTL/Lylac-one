import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

const session = vi.hoisted(() => ({ current: vi.fn(), expires: vi.fn() }));
vi.mock("@/lib/api", () => ({ default: {}, fixImageUrl: (url: string) => url, sessionStore: session, STORE_CODE: "FALLBACK" }));
const service = vi.hoisted(() => ({ trackInteraction: vi.fn(), getShopCards: vi.fn(), listShopHistory: vi.fn() }));
vi.mock("../services/shopHistory.service", () => service);

import { viewingStore } from "@/lib/storeContext";
import { placeStoreOrders } from "@/modules/order/lib/splitCheckout";
import { getSnapshot, parseGuestHistory } from "./guestHistory";
import { recordGuestOrder, trackShopInteraction, viewedStoreCode } from "./track";

const guestCodes = () => parseGuestHistory(getSnapshot(), Date.now()).map((entry) => entry.storeCode).sort();

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
  vi.clearAllMocks();
  session.current.mockReturnValue(null);
  session.expires.mockReturnValue(null);
  service.trackInteraction.mockResolvedValue(undefined);
});
afterEach(() => vi.restoreAllMocks());

describe("trackShopInteraction", () => {
  it("writes to the device for a guest", () => {
    trackShopInteraction("city", "PRODUCT_VIEW");
    expect(guestCodes()).toEqual(["CITY"]);
    expect(service.trackInteraction).not.toHaveBeenCalled();
  });

  it("tells the account when signed in, and writes nothing on the device, even if the call fails", () => {
    session.current.mockReturnValue("token");
    session.expires.mockReturnValue(Date.now() + 60_000);
    service.trackInteraction.mockRejectedValue(new Error("offline"));
    trackShopInteraction("CITY", "ADD_TO_CART");
    expect(service.trackInteraction).toHaveBeenCalledWith("CITY", "ADD_TO_CART");
    expect(getSnapshot()).toBe("");
  });

  it("treats an expired session as a guest", () => {
    session.current.mockReturnValue("token");
    session.expires.mockReturnValue(Date.now() - 1);
    trackShopInteraction("CITY", "PRODUCT_VIEW");
    expect(guestCodes()).toEqual(["CITY"]);
    expect(service.trackInteraction).not.toHaveBeenCalled();
  });
});

describe("recordGuestOrder with split checkout", () => {
  const carts = ["A", "B", "C"].map((code) => ({ store: { code } }));
  const checkout = (isAuthed: boolean, failing: string[]) =>
    placeStoreOrders({
      carts,
      place: async (cart) => {
        if (failing.includes(cart.store.code)) throw new Error("no stock");
        recordGuestOrder(isAuthed, cart.store.code);
        return { orderId: 1, method: "COD" };
      },
    });

  it.each([
    [[], ["A", "B", "C"]],
    [["B"], ["A", "C"]],
    [["A", "B", "C"], []],
  ])("records only the stores that took the order (failing: %j)", async (failing, recorded) => {
    await checkout(false, failing);
    expect(guestCodes()).toEqual(recorded);
  });

  it("records nothing for a signed-in customer", async () => {
    await checkout(true, []);
    expect(getSnapshot()).toBe("");
  });

  it("does not mark an order failed when storage fails", async () => {
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
      throw new Error("quota");
    });
    const results = await checkout(false, []);
    expect(results.every((result) => result.ok)).toBe(true);
  });
});

describe("viewedStoreCode", () => {
  it("prefers the product's shop, then the screen's, then the viewed one, then the configured one", () => {
    expect(viewedStoreCode(undefined, undefined)).toBe("FALLBACK");
    viewingStore.set("viewed");
    expect(viewedStoreCode(undefined, undefined)).toBe("VIEWED");
    expect(viewedStoreCode(undefined, "SCREEN")).toBe("SCREEN");
    expect(viewedStoreCode("PRODUCT", "SCREEN")).toBe("PRODUCT");
  });
});
