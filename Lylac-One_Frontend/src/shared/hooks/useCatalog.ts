'use client';
import { useQuery } from '@tanstack/react-query';
import { medicineApi, storeApi, contentApi } from '@/services';
import { withDistances, type PickedLocation } from '@/modules/marketplace/location';

export function useProducts(params = {}) {
  return useQuery({
    queryKey: ['products', params],
    queryFn: () => medicineApi.listProducts(params || {}),
    staleTime: 60_000,
  });
}
export function useProduct(slug: string | number | null | undefined, store?: string) {
  return useQuery({
    queryKey: ['product', slug, store ?? null],
    queryFn: () => medicineApi.getProduct(slug as string | number, store),
    enabled: !!slug,
  });
}
export function useCategories(storeCode?: string | number) {
  return useQuery({
    queryKey: ["categories", storeCode],
    queryFn: () => medicineApi.listCategories(storeCode),
    staleTime: 300_000,
  });
}
export function useManufacturers(store?: string) {
  return useQuery({
    queryKey: ['manufacturers', store ?? null],
    queryFn: () => medicineApi.listManufacturers(store),
    staleTime: 300_000,
  });
}
export function useReviews(id: string | null | undefined) {
  return useQuery({ queryKey: ['reviews', id], queryFn: () => medicineApi.listReviews(id as string), enabled: !!id });
}
export function useLiveStore(code: string | null | undefined) {
  return useQuery({ queryKey: ['store', code], queryFn: () => storeApi.getStore(code as string), enabled: !!code });
}
export function useContentBoxes() {
  return useQuery({ queryKey: ['content-boxes'], queryFn: contentApi.listContentBoxes });
}

// Stores within 10 km of the picked location, nearest first, with a distance label.
// Does not run until a location is picked.
export function useNearbyStores(location: PickedLocation | null) {
  return useQuery({
    queryKey: ["nearby-stores", location?.latitude, location?.longitude],
    queryFn: async () =>
      withDistances(await storeApi.getNearbyStores(location!.latitude, location!.longitude), location),
    enabled: location !== null,
  });
}
