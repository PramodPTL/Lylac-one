// Building the checkout request (plan module 5.3). Pure, so the payload the backend checks
// can be tested: the amount must equal the cart total the backend works out, the currency must
// be the store's, and the payment module must be one the store has turned on.

import type { Address, ReadableCustomer } from "@/types/api";

export interface PaymentMethod {
  code: string;
  paymentType: string;
  defaultSelected: boolean;
}

// Payment types the storefront can take today. Card and wallet modules need the provider's
// own page or token first (phase 8), so they are not offered yet.
const OFFLINE_TYPES = new Set(["COD", "MONEYORDER"]);

// `pay` finishes the sentence "You pay ..." on the order confirmation.
const LABELS: Record<string, { label: string; detail: string; pay: string }> = {
  cod: { label: "Cash on delivery", detail: "Pay in cash when the order reaches you.", pay: "by cash on delivery" },
  payatpharmacy: { label: "Pay at the pharmacy", detail: "Pay when you collect the order at the pharmacy.", pay: "at the pharmacy" },
  moneyorder: { label: "Money order", detail: "Send a money order; the pharmacy ships once it arrives.", pay: "by money order" },
};

export function paymentLabel(method: Pick<PaymentMethod, "code">): { label: string; detail: string; pay: string } {
  return LABELS[method.code] || { label: method.code, detail: "", pay: `by ${method.code}` };
}

/** The store's methods the storefront can take, the store's default first. */
export function offeredMethods(methods: PaymentMethod[] | null | undefined): PaymentMethod[] {
  return (methods || [])
    .filter((method) => method?.code && OFFLINE_TYPES.has(String(method.paymentType).toUpperCase()))
    .sort((a, b) => Number(b.defaultSelected) - Number(a.defaultSelected) || a.code.localeCompare(b.code));
}

export interface CheckoutForm {
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  address: string;
  city: string;
  stateProvince: string;
  postalCode: string;
  notes: string;
}

export const EMPTY_FORM: CheckoutForm = {
  firstName: "",
  lastName: "",
  email: "",
  phone: "",
  address: "",
  city: "",
  stateProvince: "",
  postalCode: "",
  notes: "",
};

/** The form filled from the signed-in customer's saved delivery (else billing) address. */
export function formFromProfile(profile: ReadableCustomer | null | undefined): CheckoutForm {
  const saved: Address = profile?.delivery?.address ? profile.delivery : profile?.billing || {};
  return {
    ...EMPTY_FORM,
    firstName: saved.firstName || profile?.firstName || "",
    lastName: saved.lastName || profile?.lastName || "",
    email: profile?.emailAddress || "",
    phone: saved.phone || "",
    address: saved.address || "",
    city: saved.city || "",
    stateProvince: saved.stateProvince || "",
    postalCode: saved.postalCode || "",
  };
}

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** Field errors by field name; an empty object means the form can be sent. */
export function validateCheckout(form: CheckoutForm, guest: boolean): Partial<Record<keyof CheckoutForm, string>> {
  const errors: Partial<Record<keyof CheckoutForm, string>> = {};
  const need = (field: keyof CheckoutForm, message: string) => {
    if (!form[field].trim()) errors[field] = message;
  };
  need("firstName", "Enter your first name.");
  need("lastName", "Enter your last name.");
  need("phone", "Enter a phone number the pharmacy can call.");
  need("address", "Enter the delivery address.");
  need("city", "Enter the city.");
  need("postalCode", "Enter the PIN or postal code.");
  if (form.phone.trim() && !/^[+\d][\d\s-]{6,}$/.test(form.phone.trim())) {
    errors.phone = "Enter a valid phone number.";
  }
  if (guest) {
    if (!form.email.trim()) errors.email = "Enter your email for the order confirmation.";
    else if (!EMAIL.test(form.email.trim())) errors.email = "Enter a valid email address.";
  }
  return errors;
}

/** The address as the backend's Address takes it, in the store's country. */
export function checkoutAddress(form: CheckoutForm, country: string): Address {
  return {
    firstName: form.firstName.trim(),
    lastName: form.lastName.trim(),
    phone: form.phone.trim(),
    address: form.address.trim(),
    city: form.city.trim(),
    stateProvince: form.stateProvince.trim() || null,
    postalCode: form.postalCode.trim(),
    country,
  };
}

export interface CheckoutPayloadInput {
  form: CheckoutForm;
  method: PaymentMethod;
  /** The cart total the backend worked out, plus the delivery charge when the store prices delivery. */
  total: number;
  /** DELIVERY or PICKUP for a store with delivery settings (ADR 0020); left out otherwise. */
  deliveryMethod?: string | null;
  currency: string;
  country: string;
  guest: boolean;
  /** Signed in: the saved address the orders go to (ADR 0041). */
  deliveryAddressId?: number | null;
}

/**
 * The body for POST /api/v1/cart/{code}/checkout (a guest, PersistableAnonymousOrder) or
 * /api/v1/auth/cart/{code}/checkout (signed in, PersistableOrder naming a saved address, ADR 0041).
 */
export function checkoutPayload({ form, method, total, currency, country, guest, deliveryMethod, deliveryAddressId }: CheckoutPayloadInput) {
  const address = checkoutAddress(form, country);
  const notes = form.notes.trim();
  return {
    currency,
    comments: notes || undefined,
    ...(deliveryMethod ? { deliveryMethod } : {}),
    ...(!guest && deliveryAddressId != null ? { deliveryAddressId } : {}),
    payment: {
      paymentModule: method.code,
      paymentType: method.paymentType,
      transactionType: "AUTHORIZECAPTURE",
      amount: total.toFixed(2),
    },
    ...(guest
      ? {
          customer: {
            emailAddress: form.email.trim(),
            firstName: address.firstName,
            lastName: address.lastName,
            billing: address,
            delivery: address,
          },
        }
      : {}),
  };
}
