import api from '@/lib/api';
import type { ReadableSavedProduct, SavedListType, SavedProductImportResult } from '@/types/api';

// The signed-in customer's saved lists (ADR 0042, customer frontend Phase 2a). The lists are the
// same at every store: reading ignores ?store=, and `pharmacy` narrows to one store. Saving names
// the product's own store.
const BASE = '/api/v1/auth/customer/saved-products';

/** The most products one list may hold (decision D2). */
export const SAVED_LIST_MAX = 100;

export async function listSaved(list: SavedListType, pharmacy?: string): Promise<ReadableSavedProduct[]> {
  const { data } = await api.get<ReadableSavedProduct[]>(BASE, { params: { list, ...(pharmacy ? { pharmacy } : {}) } });
  return Array.isArray(data) ? data : [];
}

export async function saveProduct(list: SavedListType, productId: string | number, storeCode: string, quantity?: number): Promise<void> {
  await api.put(`${BASE}/${list}/${encodeURIComponent(String(productId))}`, null, {
    params: { store: storeCode, ...(quantity ? { quantity } : {}) },
  });
}

export async function removeSaved(list: SavedListType, productId: string | number): Promise<void> {
  await api.delete(`${BASE}/${list}/${encodeURIComponent(String(productId))}`);
}

export interface ImportItem {
  productId: number;
  storeCode: string;
  quantity?: number;
}

export async function importSaved(list: SavedListType, items: ImportItem[]): Promise<SavedProductImportResult> {
  const { data } = await api.post<SavedProductImportResult>(`${BASE}/import`, { list, items: items.slice(0, SAVED_LIST_MAX) });
  return data;
}
