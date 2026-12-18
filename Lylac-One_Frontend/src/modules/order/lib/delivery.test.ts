import { describe, expect, it } from "vitest";
import type { ReadableDeliveryOption, ReadableDeliveryOptions } from "@/types/api";
import { deliveryOptionLabel, deliveryTime, linesWithDelivery, pickDelivery } from "./delivery";

const delivery = (over: Partial<ReadableDeliveryOption> = {}): ReadableDeliveryOption => ({
  method: "DELIVERY",
  available: true,
  charge: 25,
  displayCharge: "₹25.00",
  free: false,
  estimatedMinutesMin: 30,
  estimatedMinutesMax: 60,
  displayFreeDeliveryAbove: "₹500.00",
  ...over,
});
const pickup = (over: Partial<ReadableDeliveryOption> = {}): ReadableDeliveryOption => ({
  method: "PICKUP",
  available: true,
  charge: 0,
  free: true,
  ...over,
});
const priced = (...options: ReadableDeliveryOption[]): ReadableDeliveryOptions => ({ configured: true, options });

describe("pickDelivery", () => {
  it("leaves a store without delivery settings as it was", () => {
    expect(pickDelivery({ configured: false, options: [] })).toEqual({ method: null, charge: 0, option: null, problem: null });
    expect(pickDelivery(undefined).method).toBeNull();
  });

  it("starts with delivery and adds its charge", () => {
    const pick = pickDelivery(priced(delivery(), pickup()));
    expect(pick.method).toBe("DELIVERY");
    expect(pick.charge).toBe(25);
  });

  it("keeps the customer's choice when it can be used", () => {
    expect(pickDelivery(priced(delivery(), pickup()), "PICKUP")).toMatchObject({ method: "PICKUP", charge: 0 });
  });

  it("falls back to pickup when delivery cannot be used for this order", () => {
    const pick = pickDelivery(priced(delivery({ available: false, message: "Too small" }), pickup()), "DELIVERY");
    expect(pick).toMatchObject({ method: "PICKUP", charge: 0, problem: null });
  });

  it("says why when neither can be used", () => {
    const pick = pickDelivery(
      priced(delivery({ available: false, message: "This pharmacy does not deliver to PIN code 110001." }), pickup({ available: false, message: "No pickup" })),
    );
    expect(pick.method).toBeNull();
    expect(pick.problem).toBe("This pharmacy does not deliver to PIN code 110001.");
  });
});

describe("deliveryOptionLabel", () => {
  it("gives the charge, the time and the free-delivery amount", () => {
    expect(deliveryOptionLabel(delivery({ zoneName: "Indiranagar" }))).toEqual({
      label: "Delivery to Indiranagar",
      detail: "₹25.00, 30 to 60 min, free from ₹500.00",
    });
    expect(deliveryOptionLabel(delivery({ free: true, charge: 0 })).detail).toBe("Free, 30 to 60 min");
  });

  it("says why an option cannot be used", () => {
    expect(deliveryOptionLabel(delivery({ available: false, message: "Enter your PIN code to check delivery." })).detail).toBe(
      "Enter your PIN code to check delivery.",
    );
    expect(deliveryOptionLabel(pickup())).toEqual({ label: "Collect from the pharmacy", detail: "Free" });
  });

  it("words the delivery time", () => {
    expect(deliveryTime(30, 60)).toBe("30 to 60 min");
    expect(deliveryTime(45, null)).toBe("about 45 min");
    expect(deliveryTime(null, null)).toBeNull();
  });
});

describe("linesWithDelivery", () => {
  const lines = [
    { code: "order.total.subtotal", label: "Subtotal", amount: "₹130.00", grand: false },
    { code: "order.total.total", label: "Total", amount: "₹130.00", grand: true },
  ];
  const money = (value: number) => `₹${value.toFixed(2)}`;

  it("adds the delivery charge before the total and to it", () => {
    const pick = pickDelivery(priced(delivery(), pickup()));
    expect(linesWithDelivery(lines, pick, 130, money)).toEqual([
      lines[0],
      { code: "delivery", label: "Delivery", amount: "₹25.00", grand: false },
      { ...lines[1], amount: "₹155.00" },
    ]);
  });

  it("shows pickup as free and keeps the total", () => {
    const pick = pickDelivery(priced(delivery(), pickup()), "PICKUP");
    expect(linesWithDelivery(lines, pick, 130, money)[1]).toEqual({ code: "delivery", label: "Pickup", amount: "Free", grand: false });
    expect(linesWithDelivery(lines, pick, 130, money)[2]).toEqual(lines[1]);
  });

  it("leaves the lines alone for a store without delivery settings", () => {
    expect(linesWithDelivery(lines, pickDelivery({ configured: false, options: [] }), 130, money)).toBe(lines);
  });
});
