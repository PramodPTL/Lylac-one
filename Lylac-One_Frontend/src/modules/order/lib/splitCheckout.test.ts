import { describe, expect, it, vi } from "vitest";
import { checkoutSummary, NOT_ENOUGH_STOCK, orderErrorMessage, placeStoreOrders } from "./splitCheckout";

const a = { store: { code: "A", name: "City Care" } };
const b = { store: { code: "B", name: "Health Plus" } };

describe("placeStoreOrders", () => {
  it("places one order per pharmacy, one after the other, after the address is saved", async () => {
    const calls: string[] = [];
    const results = await placeStoreOrders({
      carts: [a, b],
      before: async () => {
        calls.push("address");
      },
      place: async (cart) => {
        calls.push(`order ${cart.store.code}`);
        return { orderId: cart.store.code === "A" ? 1 : 2, total: "₹10.00", method: "Cash on delivery" };
      },
    });
    expect(calls).toEqual(["address", "order A", "order B"]);
    expect(results.map((result) => [result.store.code, result.ok, result.orderId])).toEqual([
      ["A", true, 1],
      ["B", true, 2],
    ]);
    expect(checkoutSummary(results)).toBe("Your 2 orders are placed.");
  });

  it("keeps the orders placed when a later one fails, and says which failed", async () => {
    const progress = vi.fn();
    const results = await placeStoreOrders({
      carts: [a, b],
      place: async (cart) => {
        if (cart.store.code === "B") throw new Error("Out of stock");
        return { orderId: 7, method: "Cash on delivery" };
      },
      onProgress: progress,
    });
    expect(results[0]).toMatchObject({ ok: true, orderId: 7 });
    expect(results[1]).toMatchObject({ ok: false, error: "Out of stock" });
    expect(progress).toHaveBeenCalledTimes(2);
    expect(checkoutSummary(results)).toBe("1 of 2 orders are placed. The rest are still in your cart.");
  });

  it("places nothing when the address cannot be saved", async () => {
    const place = vi.fn();
    await expect(
      placeStoreOrders({
        carts: [a],
        before: async () => {
          throw new Error("Address refused");
        },
        place,
      }),
    ).rejects.toThrow("Address refused");
    expect(place).not.toHaveBeenCalled();
  });

  it("words a single order and a total failure", () => {
    expect(checkoutSummary([{ store: a.store, ok: true }])).toBe("Your order is placed.");
    expect(checkoutSummary([{ store: a.store, ok: false }])).toBe("Your order could not be placed.");
    expect(checkoutSummary([])).toBe("Nothing was ordered.");
  });

  it("names a stock refusal and keeps other messages", () => {
    expect(orderErrorMessage({ status: 400, message: "Request failed with status code 400" })).toBe(NOT_ENOUGH_STOCK);
    expect(orderErrorMessage({ status: 400, message: "Error during checkout [Not enough stock]" })).toBe(NOT_ENOUGH_STOCK);
    expect(orderErrorMessage({ status: 503, message: "Store closed" })).toBe("Store closed");
    expect(orderErrorMessage({ status: 503, message: "Request failed with status code 503" })).toBe(
      "The order could not be placed.",
    );
  });
});
