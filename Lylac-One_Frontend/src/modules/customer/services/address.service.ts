import api from '@/lib/api';
import type { PersistableCustomerAddress, ReadableCustomerAddress } from '@/types/api';

// The signed-in customer's address book (ADR 0041, customer frontend Phase 3b). The book is the
// same at every store; the shared axios client still adds ?store=, which these routes ignore.
const BASE = '/api/v1/auth/customer/addresses';

/** The most addresses one customer may keep (the backend refuses an eleventh with 409). */
export const MAX_ADDRESSES = 10;

// GET: the default first, then the most recently changed.
export async function listAddresses(): Promise<ReadableCustomerAddress[]> {
  const { data } = await api.get<ReadableCustomerAddress[]>(BASE);
  return Array.isArray(data) ? data : [];
}

// POST (201): the first address becomes the default.
export async function createAddress(body: PersistableCustomerAddress): Promise<ReadableCustomerAddress> {
  const { data } = await api.post<ReadableCustomerAddress>(BASE, body);
  return data;
}

// PUT /{id}
export async function editAddress(id: number, body: PersistableCustomerAddress): Promise<ReadableCustomerAddress> {
  const { data } = await api.put<ReadableCustomerAddress>(`${BASE}/${encodeURIComponent(String(id))}`, body);
  return data;
}

// DELETE /{id} (204): when it was the default, the most recently changed other one takes over.
export async function deleteAddress(id: number): Promise<void> {
  await api.delete(`${BASE}/${encodeURIComponent(String(id))}`);
}

// PUT /{id}/default (204): the account's own address follows it.
export async function makeDefaultAddress(id: number): Promise<void> {
  await api.put(`${BASE}/${encodeURIComponent(String(id))}/default`);
}
