import { describe, expect, it } from "vitest";
import { EMPTY_FORM } from "@/modules/order/lib/checkout";
import {
  EMPTY_BOOK_FORM,
  addressLines,
  bookPayload,
  bookPayloadFromCheckout,
  checkoutFormFrom,
  labelText,
  validateBookForm,
} from "./addressBook";

const saved = {
  id: 7,
  label: "OTHER" as const,
  customLabel: "Mum's place",
  firstName: "Asha",
  lastName: "Rao",
  phone: "+91 98765 43210",
  addressLine: "12 MG Road",
  landmark: "Opposite the park",
  city: "Pune",
  stateProvince: "Maharashtra",
  country: "IN",
  postalCode: "411001",
  defaultAddress: false,
};

const filled = {
  ...EMPTY_BOOK_FORM,
  firstName: "Asha",
  phone: "9876543210",
  addressLine: "12 MG Road",
  city: "Pune",
  postalCode: "411001",
};

describe("address book rules (ADR 0041)", () => {
  it("names an address by its custom name, else Home, Work or Other", () => {
    expect(labelText(saved)).toBe("Mum's place");
    expect(labelText({ label: "OTHER", customLabel: "  " })).toBe("Other");
    expect(labelText({ label: "WORK", customLabel: null })).toBe("Work");
  });

  it("shows the street with its landmark, then the city, state and PIN", () => {
    expect(addressLines(saved)).toEqual(["12 MG Road, Opposite the park", "Pune, Maharashtra, 411001"]);
  });

  it("asks for the name, phone, street, city and a 6-digit Indian PIN", () => {
    const errors = validateBookForm(EMPTY_BOOK_FORM);
    expect(Object.keys(errors).sort()).toEqual(["addressLine", "city", "firstName", "phone", "postalCode"]);
    expect(validateBookForm({ ...filled, postalCode: "41100" }).postalCode).toMatch(/6-digit/);
    expect(validateBookForm({ ...filled, postalCode: "011001" }).postalCode).toMatch(/6-digit/);
    expect(validateBookForm({ ...filled, phone: "call me" }).phone).toMatch(/valid phone/);
    expect(validateBookForm({ ...filled, label: "OTHER", customLabel: "x".repeat(41) }).customLabel).toMatch(/40/);
    expect(validateBookForm(filled)).toEqual({});
  });

  it("sends a custom name only with Other, and empty optional fields as null", () => {
    expect(bookPayload({ ...filled, label: "HOME", customLabel: "ignored" })).toMatchObject({
      label: "HOME",
      customLabel: null,
      lastName: null,
      landmark: null,
      country: "IN",
    });
    expect(bookPayload({ ...filled, label: "OTHER", customLabel: " Gym " }, "IN", true)).toMatchObject({
      customLabel: "Gym",
      defaultAddress: true,
    });
    expect("defaultAddress" in bookPayload(filled)).toBe(false);
  });

  it("turns a checkout address into a book entry and back", () => {
    const typed = { ...EMPTY_FORM, firstName: "Ravi", lastName: "K", phone: "9000000001", address: "4 Hill St", city: "Pune", postalCode: "411004", notes: "Ring" };
    expect(bookPayloadFromCheckout(typed, "IN")).toMatchObject({ label: "HOME", addressLine: "4 Hill St", firstName: "Ravi" });
    expect(checkoutFormFrom(saved, typed)).toMatchObject({
      firstName: "Asha",
      address: "12 MG Road, Opposite the park",
      postalCode: "411001",
      notes: "Ring",
    });
  });
});
