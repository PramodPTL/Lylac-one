import api from "@/lib/api";

// The signed-in customer's saved pharmacies (brand site plan, module 6.6), at most 100.
const BASE = "/api/v1/auth/customer/favourite-stores";

/** ReadableDirectoryStore. */
export interface ListedStore {
  code: string;
  name: string;
  slug: string;
  city: string | null;
  address: string | null;
  acceptingOrders: boolean;
}

export async function listSavedStores(): Promise<ListedStore[]> {
  const { data } = await api.get<ListedStore[]>(BASE);
  return Array.isArray(data) ? data : [];
}

export async function saveStore(code: string): Promise<void> {
  await api.put(`${BASE}/${encodeURIComponent(code)}`, null);
}

export async function removeSavedStore(code: string): Promise<void> {
  await api.delete(`${BASE}/${encodeURIComponent(code)}`);
}
