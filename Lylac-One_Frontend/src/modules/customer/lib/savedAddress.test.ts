import { describe, expect, it } from "vitest";
import {
  addressFormFromProfile,
  hasSavedAddress,
  savedAddressPayload,
  validateAddress,
} from "./savedAddress";
import type { ReadableCustomer } from "@/types/api";

const delivery = {
  firstName: "Asha",
  lastName: "Rao",
  phone: "9000000000",
  address: "12 MG Road",
  city: "Bengaluru",
  stateProvince: "KA",
  postalCode: "560001",
  country: "IN",
};

describe("saved address", () => {
  it("starts from the delivery address, as checkout does", () => {
    const profile: ReadableCustomer = { emailAddress: "a@b.test", billing: { firstName: "Other" }, delivery };
    expect(addressFormFromProfile(profile)).toEqual({
      firstName: "Asha",
      lastName: "Rao",
      phone: "9000000000",
      address: "12 MG Road",
      city: "Bengaluru",
      stateProvince: "KA",
      postalCode: "560001",
    });
  });

  it("falls back to the billing address and then to the account name", () => {
    expect(addressFormFromProfile({ billing: { address: "1 Park St", city: "Kolkata" } }).address).toBe("1 Park St");
    expect(addressFormFromProfile({ firstName: "Ravi" }).firstName).toBe("Ravi");
    expect(hasSavedAddress({ firstName: "Ravi" })).toBe(false);
    expect(hasSavedAddress({ billing: { address: "1 Park St" } })).toBe(true);
  });

  it("asks for the fields a delivery needs", () => {
    const errors = validateAddress(addressFormFromProfile(null));
    expect(Object.keys(errors).sort()).toEqual(["address", "city", "firstName", "lastName", "phone", "postalCode"]);
    expect(validateAddress({ ...addressFormFromProfile({ delivery }), phone: "12" }).phone).toBe(
      "Enter a valid phone number.",
    );
    expect(validateAddress(addressFormFromProfile({ delivery }))).toEqual({});
  });

  it("sends only the delivery address, trimmed, in the saved country", () => {
    const form = { ...addressFormFromProfile({ delivery }), city: " Mysuru ", stateProvince: "" };
    expect(savedAddressPayload(form, { delivery: { ...delivery, country: "NP" } })).toEqual({
      delivery: {
        firstName: "Asha",
        lastName: "Rao",
        phone: "9000000000",
        address: "12 MG Road",
        city: "Mysuru",
        stateProvince: null,
        postalCode: "560001",
        country: "NP",
      },
    });
    expect(savedAddressPayload(form, null).delivery?.country).toBe("IN");
  });
});
