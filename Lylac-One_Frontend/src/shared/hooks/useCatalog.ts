'use client';
import { useInfiniteQuery, useQuery } from '@tanstack/react-query';
import { medicineApi, storeApi } from '@/services';
import { withDistanceLabels, withDistances, type PickedLocation } from '@/modules/marketplace/location';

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
export function useLiveStore(code: string | null | undefined) {
  return useQuery({ queryKey: ['store', code], queryFn: () => storeApi.getStore(code as string), enabled: !!code });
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

/** Pharmacies a page of the nearby list holds. */
export const NEARBY_PAGE = 20;

/**
 * The pharmacies near a location page by page, filtered by name and sorted on the server (ADR 0050).
 */
export function useNearbyStorePages(location: PickedLocation | null, q: string, sort: "distance" | "name") {
  const query = useInfiniteQuery({
    queryKey: ["nearby-store-pages", location?.latitude, location?.longitude, q, sort],
    queryFn: ({ pageParam }) => storeApi.getNearbyStorePage(location!.latitude, location!.longitude, { page: pageParam, count: NEARBY_PAGE, q, sort }),
    initialPageParam: 0,
    getNextPageParam: (last, pages) => (pages.length < (last.totalPages ?? 0) ? pages.length : undefined),
    enabled: location !== null,
  });
  const pages = query.data?.pages || [];
  return {
    stores: withDistanceLabels(pages.flatMap((page) => page.stores), location),
    total: pages[0]?.total ?? 0,
    isLoading: query.isLoading,
    isError: query.isError,
    hasMore: Boolean(query.hasNextPage),
    loadingMore: query.isFetchingNextPage,
    more: () => query.fetchNextPage(),
    refetch: () => query.refetch(),
  };
}
