import api from "@/lib/api";
import { normalizeProduct, type NormalizedProduct } from "@/modules/medicine/services/medicine.service";
import type { ListedStore } from "@/modules/saved/services/savedStores.service";
import type { ReadableProduct } from "@/types/api";

// Lylac-One's own lists across pharmacies (brand site plan, modules 6.2, 6.3 and 8.1). The API sends
// only pharmacies that agreed to be listed, and only products known to need no prescription.

export type ProductSort = "name" | "newest";
export type ListedProduct = { store: ListedStore; product: NormalizedProduct };
export type Page<T> = { items: T[]; total: number; totalPages: number };

/** Pages count from 0 here, as in the API. */
export async function listMedicines(query: { q?: string; sort?: ProductSort; page?: number; count?: number }): Promise<Page<ListedProduct>> {
  const { data } = await api.get<{ products?: { store: ListedStore; product: ReadableProduct }[]; recordsTotal?: number; totalPages?: number }>(
    "/api/v1/directory/products",
    { params: { page: query.page ?? 0, count: query.count ?? 24, sort: query.sort ?? "name", ...(query.q ? { q: query.q } : {}) } },
  );
  return {
    items: (data?.products ?? []).flatMap(({ store, product }) => {
      const normalized = normalizeProduct(product);
      return normalized ? [{ store, product: normalized }] : [];
    }),
    total: data?.recordsTotal ?? 0,
    totalPages: data?.totalPages ?? 0,
  };
}

export type ListedCity = { name: string; pharmacies: number };

export async function listCities(): Promise<ListedCity[]> {
  const { data } = await api.get<ListedCity[]>("/api/v1/directory/cities");
  return Array.isArray(data) ? data : [];
}

/** The listed pharmacies by name, in one city or in all. */
export async function listPharmacies(query: { city?: string; q?: string; page?: number; count?: number }): Promise<Page<ListedStore>> {
  const { data } = await api.get<{ stores?: ListedStore[]; recordsTotal?: number; totalPages?: number }>("/api/v1/directory/stores", {
    params: { page: query.page ?? 0, count: query.count ?? 24, ...(query.city ? { city: query.city } : {}), ...(query.q ? { q: query.q } : {}) },
  });
  return { items: data?.stores ?? [], total: data?.recordsTotal ?? 0, totalPages: data?.totalPages ?? 0 };
}
