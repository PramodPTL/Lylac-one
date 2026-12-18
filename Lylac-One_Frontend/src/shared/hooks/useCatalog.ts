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
export function useProduct(slug) {
  return useQuery({
    queryKey: ['product', slug],
    queryFn: () => medicineApi.getProduct(slug),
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
export function useManufacturers() {
  return useQuery({ queryKey: ['manufacturers'], queryFn: medicineApi.listManufacturers, staleTime: 300_000 });
}
export function useReviews(id) {
  return useQuery({ queryKey: ['reviews', id], queryFn: () => medicineApi.listReviews(id), enabled: !!id });
}
export function useLiveStore(code) {
  return useQuery({ queryKey: ['store', code], queryFn: () => storeApi.getStore(code), enabled: !!code });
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
