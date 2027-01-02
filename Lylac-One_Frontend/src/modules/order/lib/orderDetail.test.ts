import { describe, expect, it } from "vitest";
import {
  addressLines,
  canCustomerCancel,
  deliveryMethodLabel,
  isActiveOrder,
  orderDate,
  orderDetailView,
  orderStatusLabel,
  orderTimeline,
  stepTime,
} from "./orderDetail";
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
  it("names what one ordered item is (units plan, phase 5)", () => {
    const view = orderDetailView({
      ...ORDER,
      products: [{ id: 3, sku: "DOLO", orderedQuantity: 2, productName: "Dolo 650", soldAs: { unit: "STRIP", factor: 15, baseUnit: "TABLET" } }],
    });
    expect(view.items[0].unit).toBe("1 strip · 15 tablets");
  });

  it("shows the order's real lines, totals, payment and address", () => {
    const view = orderDetailView(ORDER);
    expect(view.status).toBe("Order placed");
    expect(view.date).toBe("18 Dec 2026");
    expect(view.storeName).toBe("Lylac Pharmacy");
    expect(view.storeCode).toBe("DEFAULT");
    expect(view.items).toEqual([
      { key: "2", name: "Crocin 500", sku: "P5CROCIN", quantity: 3, unit: "", image: null, price: "", subTotal: "", discount: "" },
    ]);
    expect(view.totals.map((line) => line.label)).toEqual(["Subtotal", "Total"]);
    expect(view.totals[1].amount).toBe("₹90.00");
    expect(view.payment).toBe("Cash on delivery");
    expect(view.delivery).toEqual(["Asha Rao", "12 MG Road", "Pune, MH, 411001", "9000000002"]);
    expect(view.comments).toBe("Please ring the bell");
  });

  it("shows line pictures and prices, how the order comes and the pharmacy's contact (Phase 4, 4.5)", () => {
    const view = orderDetailView({
      ...ORDER,
      attributes: [{ key: "deliveryMethod", value: "PICKUP" }],
      products: [{ id: 2, sku: "P5CROCIN", orderedQuantity: 3, price: "₹30.00", subTotal: "₹90.00", image: "/crocin.jpg", productName: "Crocin 500" }],
      store: { code: "DEFAULT", name: "Lylac Pharmacy", phone: " +91 20 5555 0100 ", profile: { slug: "lylac", whatsappNumber: "+91 98765 43210" } },
    });
    expect(view.items[0]).toMatchObject({ image: "/crocin.jpg", price: "₹30.00", subTotal: "₹90.00" });
    expect(view.method).toBe("Pickup at the pharmacy");
    expect(view.storePhone).toBe("+91 20 5555 0100");
    expect(view.storeSlug).toBe("lylac");
    expect(view.storeWhatsapp).toBe("+91 98765 43210");
    expect(view.active).toBe(true);
  });

  it("knows which orders are still moving and how they come", () => {
    expect(isActiveOrder("OUT_FOR_DELIVERY")).toBe(true);
    expect(isActiveOrder("delivered")).toBe(false);
    expect(isActiveOrder("CANCELED")).toBe(false);
    expect(deliveryMethodLabel({ attributes: [{ key: "deliveryMethod", value: "delivery" }] })).toBe("Delivery");
    expect(deliveryMethodLabel({ attributes: null })).toBe("");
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
    expect(view.totals).toEqual([{ code: "order.total.total", label: "Total", amount: "₹12.50", grand: true }]);
    expect(view.delivery).toEqual(["Ravi", "Mumbai"]);
    expect(view.items[0]).toMatchObject({ name: "X1", quantity: 1 });
    expect(view.payment).toBe("");
  });
});

const IST = "Asia/Kolkata";
const states = (steps: { status: string; state: string }[]) => steps.map((step) => `${step.status}:${step.state}`);

describe("orderTimeline", () => {
  it("follows the delivery path with the time of each step reached", () => {
    const steps = orderTimeline(
      "OUT_FOR_DELIVERY",
      [
        { status: "ORDERED", date: "2026-12-18T04:30:00Z" },
        { status: "PROCESSED", date: "2026-12-18T05:00:00Z" },
        { status: "OUT_FOR_DELIVERY", date: "2026-12-18T09:15:00Z" },
      ],
      IST,
    );
    expect(states(steps)).toEqual(["ORDERED:done", "PROCESSED:done", "OUT_FOR_DELIVERY:current", "DELIVERED:upcoming"]);
    expect(steps.map((step) => step.label)).toEqual(["Order placed", "Being prepared", "Out for delivery", "Delivered"]);
    expect(steps[0].time).toBe("18 Dec, 10:00 am");
    expect(steps[2].time).toBe("18 Dec, 2:45 pm");
    expect(steps[3].time).toBe("");
  });

  it("switches to the pickup path once the order is ready for pickup", () => {
    const steps = orderTimeline("DELIVERED", [
      { status: "ORDERED", date: "2026-12-18T04:30:00Z" },
      { status: "PROCESSED", date: "2026-12-18T05:00:00Z" },
      { status: "READY_FOR_PICKUP", date: "2026-12-18T06:00:00Z" },
      { status: "DELIVERED", date: "2026-12-18T08:00:00Z" },
    ], IST);
    expect(states(steps)).toEqual(["ORDERED:done", "PROCESSED:done", "READY_FOR_PICKUP:done", "DELIVERED:done"]);
    expect(steps[3].label).toBe("Collected");
  });

  it("ticks every step once the order is delivered", () => {
    const steps = orderTimeline("DELIVERED", undefined);
    expect(states(steps)).toEqual(["ORDERED:done", "PROCESSED:done", "OUT_FOR_DELIVERY:done", "DELIVERED:done"]);
  });

  it("goes back to being prepared after a failed delivery", () => {
    const steps = orderTimeline("PROCESSED", [
      { status: "ORDERED", date: "2026-12-18T04:30:00Z" },
      { status: "PROCESSED", date: "2026-12-18T05:00:00Z" },
      { status: "OUT_FOR_DELIVERY", date: "2026-12-18T06:00:00Z" },
      { status: "PROCESSED", date: "2026-12-18T07:30:00Z" },
    ], IST);
    expect(states(steps)).toEqual(["ORDERED:done", "PROCESSED:current", "OUT_FOR_DELIVERY:upcoming", "DELIVERED:upcoming"]);
    expect(steps[1].time).toBe("18 Dec, 1:00 pm");
  });

  it("ends a cancelled order at the cancel, with only the steps it reached", () => {
    const steps = orderTimeline("CANCELED", [
      { status: "ORDERED", date: "2026-12-18T04:30:00Z" },
      { status: "PROCESSED", date: "2026-12-18T05:00:00Z" },
      { status: "CANCELED", date: "2026-12-18T05:10:00Z" },
    ], IST);
    expect(states(steps)).toEqual(["ORDERED:done", "PROCESSED:done", "CANCELED:current"]);
    expect(steps[2].label).toBe("Cancelled");
  });

  it("works from the status alone when the backend sends no history", () => {
    const steps = orderTimeline("processed", undefined);
    expect(states(steps)).toEqual(["ORDERED:done", "PROCESSED:current", "OUT_FOR_DELIVERY:upcoming", "DELIVERED:upcoming"]);
    expect(steps.every((step) => step.time === "")).toBe(true);
  });

  it("is part of the order detail view", () => {
    const view = orderDetailView({ ...ORDER, statusHistory: [{ status: "ORDERED", date: "2026-12-18T04:30:00Z" }] }, IST);
    expect(states(view.timeline)[0]).toBe("ORDERED:current");
    expect(view.timeline[0].time).toBe("18 Dec, 10:00 am");
  });

  it("leaves a missing or broken time empty", () => {
    expect(stepTime(null)).toBe("");
    expect(stepTime("not a date")).toBe("");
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

  it("knows the state of the invoice and the credit note (Phase 4, 4.2 and N3)", () => {
    expect(orderDetailView({ ...ORDER }).invoice).toEqual({ state: "none", number: "" });
    expect(orderDetailView({ ...ORDER, invoice: { available: false } }).invoice).toEqual({ state: "pending", number: "" });
    const issued = orderDetailView({
      ...ORDER,
      invoice: { available: true, number: " SI/2026/7 ", date: "2026-12-23" },
      creditNote: { available: true, number: "CN/2026/1", date: "2026-12-24" },
    });
    expect(issued.invoice).toEqual({ state: "ready", number: "SI/2026/7" });
    expect(issued.creditNote).toEqual({ state: "ready", number: "CN/2026/1" });
    expect(orderDetailView({ ...ORDER, creditNote: { available: false } }).creditNote).toEqual({ state: "none", number: "" });
  });

  it("offers cancelling only while the order is placed, and names a customer's cancel (Phase 4, 4.3)", () => {
    expect(canCustomerCancel({ orderStatus: "ORDERED", nextStatuses: ["PROCESSED", "CANCELED"] })).toBe(true);
    expect(canCustomerCancel({ orderStatus: "PROCESSED", nextStatuses: ["OUT_FOR_DELIVERY", "CANCELED"] })).toBe(false);
    expect(canCustomerCancel({ orderStatus: "ORDERED", nextStatuses: [] })).toBe(false);
    const history = [
      { status: "ORDERED", date: "2026-12-18T04:30:00Z" },
      { status: "CANCELED", date: "2026-12-18T05:00:00Z", byCustomer: true },
    ];
    expect(orderTimeline("CANCELED", history).at(-1)?.label).toBe("Cancelled by you");
    expect(orderTimeline("CANCELED", [history[0], { ...history[1], byCustomer: false }]).at(-1)?.label).toBe("Cancelled");
  });
});

describe("orderDetailView with an offer (storefront plan R3)", () => {
  it("shows the code, the saving and each line's share", () => {
    const view = orderDetailView({
      id: 9, currency: "INR", orderStatus: "ORDERED",
      products: [{ id: 1, sku: "A", productName: "Balm", orderedQuantity: 2, discount: 10 }, { id: 2, sku: "B", productName: "Rx", orderedQuantity: 1 }],
      offer: { code: "SAVE10", title: "10% off", discount: 10, status: "USED" },
    });
    expect(view.offer).toEqual({ code: "SAVE10", title: "10% off", saving: "₹10.00", released: false });
    expect(view.items.map((item) => item.discount)).toEqual(["₹10.00", ""]);
    expect(orderDetailView({ id: 9, offer: { code: "SAVE10", discount: 10, status: "RELEASED" } }).offer?.released).toBe(true);
    expect(orderDetailView({ id: 9 }).offer).toBeNull();
  });
});
