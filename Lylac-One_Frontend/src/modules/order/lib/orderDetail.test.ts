import { describe, expect, it } from "vitest";
import { addressLines, orderDate, orderDetailView, orderStatusLabel } from "./orderDetail";
import type { ReadableOrder } from "@/types/api";

// The shape GET /api/v1/auth/orders/{id} returned for a cash on delivery order on a local backend.
const ORDER: ReadableOrder = {
  id: 51,
  orderStatus: "ORDERED",
  datePurchased: "2026-12-18T00:00:00.000+00:00",
  currency: "INR",
  paymentModule: "cod",
  paymentType: "COD",
  comments: "Please ring the bell",
  totals: [
    { code: "order.total.total", value: 90 },
    { code: "order.total.subtotal", value: 90 },
  ],
  products: [
    { id: 2, sku: "P5CROCIN", orderedQuantity: 3, product: { sku: "P5CROCIN", description: { name: "Crocin 500" } } },
  ],
  delivery: { firstName: "Asha", lastName: "Rao", address: "12 MG Road", city: "Pune", stateProvince: "MH", postalCode: "411001", phone: "9000000002" },
  store: { code: "DEFAULT", name: "Lylac Pharmacy" },
};

describe("orderDetailView", () => {
  it("shows the order's real lines, totals, payment and address", () => {
    const view = orderDetailView(ORDER);
    expect(view.status).toBe("Order placed");
    expect(view.date).toBe("18 Dec 2026");
    expect(view.storeName).toBe("Lylac Pharmacy");
    expect(view.storeCode).toBe("DEFAULT");
    expect(view.items).toEqual([{ key: "2", name: "Crocin 500", sku: "P5CROCIN", quantity: 3 }]);
    expect(view.totals.map((line) => line.label)).toEqual(["Subtotal", "Total"]);
    expect(view.totals[1].amount).toBe("₹90.00");
    expect(view.payment).toBe("Cash on delivery");
    expect(view.delivery).toEqual(["Asha Rao", "12 MG Road", "Pune, MH, 411001", "9000000002"]);
    expect(view.comments).toBe("Please ring the bell");
  });

  it("falls back to the billing address and the single total", () => {
    const view = orderDetailView({
      id: 7,
      orderStatus: "delivered",
      total: { code: "order.total.total", value: 12.5 },
      billing: { firstName: "Ravi", city: "Mumbai" },
      products: [{ sku: "X1" }],
    });
    expect(view.status).toBe("Delivered");
    expect(view.totals).toEqual([{ code: "order.total.total", label: "Total", amount: "12.50", grand: true }]);
    expect(view.delivery).toEqual(["Ravi", "Mumbai"]);
    expect(view.items[0]).toMatchObject({ name: "X1", quantity: 1 });
    expect(view.payment).toBe("");
  });
});

describe("helpers", () => {
  it("labels an unknown status plainly", () => {
    expect(orderStatusLabel("ON_HOLD")).toBe("On hold");
    expect(orderStatusLabel(null)).toBe("Unknown");
  });
  it("leaves a missing date empty", () => {
    expect(orderDate(null)).toBe("");
    expect(orderDate("not a date")).toBe("not a date");
  });
  it("drops empty address parts", () => {
    expect(addressLines({ address: " ", city: "Pune" })).toEqual(["Pune"]);
    expect(addressLines(null)).toEqual([]);
  });
});
