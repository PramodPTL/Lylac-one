// The customer's saved delivery address (plan module 10e). Checkout fills its form from this
// address and saves it again when an order is placed; the Saved address screen changes it
// between orders through PATCH /api/v1/auth/customer/address.

import {
  checkoutAddress,
  formFromProfile,
  validateCheckout,
  type CheckoutForm,
} from "@/modules/order/lib/checkout";
import type { PersistableCustomer, ReadableCustomer } from "@/types/api";

export type AddressForm = Omit<CheckoutForm, "email" | "notes">;
export type AddressErrors = Partial<Record<keyof AddressForm, string>>;

export const ADDRESS_FIELDS: ReadonlyArray<{
  name: keyof AddressForm;
  label: string;
  autoComplete: string;
  type?: string;
}> = [
  { name: "firstName", label: "First name", autoComplete: "given-name" },
  { name: "lastName", label: "Last name", autoComplete: "family-name" },
  { name: "phone", label: "Phone", autoComplete: "tel", type: "tel" },
  { name: "address", label: "House, street and area", autoComplete: "street-address" },
  { name: "city", label: "City", autoComplete: "address-level2" },
  { name: "stateProvince", label: "State", autoComplete: "address-level1" },
  { name: "postalCode", label: "PIN code", autoComplete: "postal-code" },
];

/** The form as checkout would fill it: the delivery address, else the billing address. */
export function addressFormFromProfile(profile: ReadableCustomer | null | undefined): AddressForm {
  const form = formFromProfile(profile);
  return {
    firstName: form.firstName,
    lastName: form.lastName,
    phone: form.phone,
    address: form.address,
    city: form.city,
    stateProvince: form.stateProvince,
    postalCode: form.postalCode,
  };
}

/** Whether the customer has a street address saved yet. */
export function hasSavedAddress(profile: ReadableCustomer | null | undefined): boolean {
  return !!(profile?.delivery?.address || profile?.billing?.address);
}

/** The same checks checkout makes on these fields. */
export function validateAddress(form: AddressForm): AddressErrors {
  return validateCheckout({ ...form, email: "", notes: "" }, false);
}

/**
 * The PATCH body: the delivery address only. The billing address holds the name shown on the
 * account, which Personal information changes. The country stays the saved one (India when
 * none is saved), since the screen has no country field.
 */
export function savedAddressPayload(
  form: AddressForm,
  profile: ReadableCustomer | null | undefined,
): PersistableCustomer {
  const country = profile?.delivery?.country || profile?.billing?.country || "IN";
  return { delivery: checkoutAddress({ ...form, email: "", notes: "" }, country) };
}
