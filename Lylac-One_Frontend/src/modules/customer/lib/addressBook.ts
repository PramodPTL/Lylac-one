// The address book's form rules and labels (ADR 0041, customer frontend Phase 3b). The backend
// checks the same rules; these give the customer the reason before a request is sent.

import type { CheckoutForm } from '@/modules/order/lib/checkout';
import type { AddressLabel, PersistableCustomerAddress, ReadableCustomerAddress } from '@/types/api';
import { type Translate, english, msg } from "@/i18n/translate";

export const CUSTOM_LABEL_MAX = 40;

export const LABELS: ReadonlyArray<{ value: AddressLabel; text: string }> = [
  { value: 'HOME', text: msg('Home') },
  { value: 'WORK', text: msg('Work') },
  { value: 'OTHER', text: msg('Other') },
];

export interface BookForm {
  label: AddressLabel;
  customLabel: string;
  firstName: string;
  lastName: string;
  phone: string;
  addressLine: string;
  landmark: string;
  city: string;
  stateProvince: string;
  postalCode: string;
}

export type BookErrors = Partial<Record<keyof BookForm, string>>;

export const EMPTY_BOOK_FORM: BookForm = {
  label: 'HOME',
  customLabel: '',
  firstName: '',
  lastName: '',
  phone: '',
  addressLine: '',
  landmark: '',
  city: '',
  stateProvince: '',
  postalCode: '',
};

/** What the customer calls the address: the custom name for Other, else Home or Work. */
export function labelText(address: Pick<ReadableCustomerAddress, 'label' | 'customLabel'>): string {
  if (address.label === 'OTHER') return address.customLabel?.trim() || 'Other';
  return LABELS.find((l) => l.value === address.label)?.text ?? 'Home';
}

/** The address as two short lines: street and landmark, then city, state and PIN. */
export function addressLines(a: ReadableCustomerAddress): [string, string] {
  const first = [a.addressLine, a.landmark].filter((part) => part && part.trim()).join(', ');
  const second = [a.city, a.stateProvince, a.postalCode].filter((part) => part && part.trim()).join(', ');
  return [first, second];
}

export function bookFormFrom(a: ReadableCustomerAddress): BookForm {
  return {
    label: a.label,
    customLabel: a.customLabel ?? '',
    firstName: a.firstName ?? '',
    lastName: a.lastName ?? '',
    phone: a.phone ?? '',
    addressLine: a.addressLine ?? '',
    landmark: a.landmark ?? '',
    city: a.city ?? '',
    stateProvince: a.stateProvince ?? '',
    postalCode: a.postalCode ?? '',
  };
}

/** Field errors; an empty object means the form can be sent. Indian PIN codes are 6 digits. */
export function validateBookForm(form: BookForm, country = 'IN', t: Translate = english): BookErrors {
  const errors: BookErrors = {};
  const need = (field: keyof BookForm, message: string) => {
    if (!String(form[field] ?? '').trim()) errors[field] = message;
  };
  need('firstName', msg('Enter the name of the person receiving the order.'));
  need('phone', msg('Enter a phone number the pharmacy can call.'));
  need('addressLine', msg('Enter the house, street and area.'));
  need('city', msg('Enter the city.'));
  need('postalCode', msg('Enter the PIN code.'));
  const phone = form.phone.trim();
  if (phone && !/^\+?[0-9][0-9 ()-]{6,19}$/.test(phone)) errors.phone = msg('Enter a valid phone number.');
  const pin = form.postalCode.trim();
  if (pin && country === 'IN' && !/^[1-9][0-9]{5}$/.test(pin)) errors.postalCode = msg('Enter a 6-digit PIN code.');
  if (form.label === 'OTHER' && form.customLabel.trim().length > CUSTOM_LABEL_MAX) {
    errors.customLabel = t('Use at most {count} characters.', { count: CUSTOM_LABEL_MAX });
  }
  return errors;
}

export function bookPayload(form: BookForm, country = 'IN', makeDefault = false): PersistableCustomerAddress {
  const trimmed = (value: string) => value.trim() || null;
  return {
    label: form.label,
    customLabel: form.label === 'OTHER' ? trimmed(form.customLabel) : null,
    firstName: form.firstName.trim(),
    lastName: trimmed(form.lastName),
    phone: form.phone.trim(),
    addressLine: form.addressLine.trim(),
    landmark: trimmed(form.landmark),
    city: form.city.trim(),
    stateProvince: trimmed(form.stateProvince),
    country,
    postalCode: form.postalCode.trim(),
    ...(makeDefault ? { defaultAddress: true } : {}),
  };
}

/** A new address typed at checkout, as a book entry (label Home; the landmark is not asked there). */
export function bookPayloadFromCheckout(form: CheckoutForm, country: string): PersistableCustomerAddress {
  return bookPayload(
    {
      ...EMPTY_BOOK_FORM,
      firstName: form.firstName,
      lastName: form.lastName,
      phone: form.phone,
      addressLine: form.address,
      city: form.city,
      stateProvince: form.stateProvince,
      postalCode: form.postalCode,
    },
    country,
  );
}

/** The checkout form filled from a saved address (the e-mail and notes stay as they are). */
export function checkoutFormFrom(a: ReadableCustomerAddress, current: CheckoutForm): CheckoutForm {
  const [street] = addressLines(a);
  return {
    ...current,
    firstName: a.firstName ?? '',
    lastName: a.lastName ?? '',
    phone: a.phone ?? '',
    address: street,
    city: a.city ?? '',
    stateProvince: a.stateProvince ?? '',
    postalCode: a.postalCode ?? '',
  };
}
