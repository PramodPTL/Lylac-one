import { describe, expect, it } from "vitest";
import {
  EMPTY_FORM,
  checkoutPayload,
  formFromProfile,
  offeredMethods,
  paymentLabel,
  validateCheckout,
  type CheckoutForm,
} from "./checkout";

const form: CheckoutForm = {
  ...EMPTY_FORM,
  firstName: " Asha ",
  lastName: "Rao",
  email: "asha@example.test",
  phone: "9000000002",
  address: "12 MG Road",
  city: "Pune",
  stateProvince: "MH",
  postalCode: "411001",
  notes: "Ring the bell",
};
const cod = { code: "cod", paymentType: "COD", defaultSelected: true };

describe("offeredMethods", () => {
  it("keeps the offline methods, the store's default first", () => {
    expect(
      offeredMethods([
        { code: "stripe", paymentType: "CREDITCARD", defaultSelected: true },
        { code: "payatpharmacy", paymentType: "COD", defaultSelected: false },
        cod,
      ]).map((method) => method.code),
    ).toEqual(["cod", "payatpharmacy"]);
    expect(offeredMethods(null)).toEqual([]);
  });

  it("names them for the customer", () => {
    expect(paymentLabel(cod).label).toBe("Cash on delivery");
    expect(paymentLabel({ code: "payatpharmacy" }).label).toBe("Pay at the pharmacy");
    expect(paymentLabel({ code: "other" }).label).toBe("other");
  });

  it("finishes the confirmation's 'You pay ...' sentence", () => {
    expect(paymentLabel(cod).pay).toBe("by cash on delivery");
    expect(paymentLabel({ code: "payatpharmacy" }).pay).toBe("at the pharmacy");
  });
});

describe("validateCheckout", () => {
  it("accepts a complete form", () => {
    expect(validateCheckout(form, true)).toEqual({});
  });

  it("asks a guest for an email and everyone for the address", () => {
    const errors = validateCheckout({ ...form, email: "nope", city: " " }, true);
    expect(Object.keys(errors).sort()).toEqual(["city", "email"]);
    expect(validateCheckout({ ...form, email: "" }, false)).toEqual({});
  });

  it("refuses a phone number that cannot be called", () => {
    expect(validateCheckout({ ...form, phone: "abc" }, false).phone).toMatch(/valid phone/);
  });
});

describe("checkoutPayload", () => {
  it("sends the backend's total, the store currency and the chosen module", () => {
    const payload = checkoutPayload({ form, method: cod, total: 130, currency: "INR", country: "IN", guest: false });
    expect(payload).toEqual({
      currency: "INR",
      comments: "Ring the bell",
      payment: { paymentModule: "cod", paymentType: "COD", transactionType: "AUTHORIZECAPTURE", amount: "130.00" },
    });
  });

  it("adds the guest's contact and address", () => {
    const payload = checkoutPayload({ form, method: cod, total: 99.5, currency: "INR", country: "IN", guest: true });
    expect(payload.customer).toMatchObject({
      emailAddress: "asha@example.test",
      firstName: "Asha",
      billing: { address: "12 MG Road", city: "Pune", postalCode: "411001", country: "IN", stateProvince: "MH" },
      delivery: { address: "12 MG Road" },
    });
    expect(payload.payment.amount).toBe("99.50");
  });

  it("names the chosen saved address when signed in, never for a guest (ADR 0041)", () => {
    expect(checkoutPayload({ form, method: cod, total: 130, currency: "INR", country: "IN", guest: false, deliveryAddressId: 901 }))
      .toMatchObject({ deliveryAddressId: 901 });
    const guest = checkoutPayload({ form, method: cod, total: 130, currency: "INR", country: "IN", guest: true, deliveryAddressId: 901 });
    expect("deliveryAddressId" in guest).toBe(false);
  });

  it("sends the delivery method when the store prices delivery", () => {
    const payload = checkoutPayload({ form, method: cod, total: 155, currency: "INR", country: "IN", guest: false, deliveryMethod: "DELIVERY" });
    expect(payload).toMatchObject({ deliveryMethod: "DELIVERY", payment: { amount: "155.00" } });
  });
});

describe("formFromProfile", () => {
  it("fills the form from the saved delivery address", () => {
    expect(
      formFromProfile({
        emailAddress: "a@b.test",
        firstName: "Profile",
        billing: { address: "Billing road", city: "Mumbai" },
        delivery: { address: "Home road", city: "Pune", firstName: "Asha", postalCode: "411001" },
      }),
    ).toMatchObject({ email: "a@b.test", firstName: "Asha", address: "Home road", city: "Pune", postalCode: "411001" });
  });

  it("uses the billing address when there is no delivery address", () => {
    expect(formFromProfile({ billing: { address: "Billing road" } }).address).toBe("Billing road");
    expect(formFromProfile(undefined)).toEqual(EMPTY_FORM);
  });
});
