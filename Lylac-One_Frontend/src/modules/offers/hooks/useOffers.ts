"use client";

import { useQuery } from "@tanstack/react-query";
import { ALL_OFF, getStorefrontFeatures, listStoreOffers } from "../services/offers.service";

/** Which switched features are on; everything off until the server says otherwise. */
export function useStorefrontFeatures() {
  const query = useQuery({ queryKey: ["storefront-features"], queryFn: getStorefrontFeatures, staleTime: 5 * 60_000 });
  return query.data ?? ALL_OFF;
}

/** The store's live offers, read only while offers are switched on. */
export function useStoreOffers(store: string | null | undefined) {
  const features = useStorefrontFeatures();
  const enabled = features.offers && !!store;
  const query = useQuery({
    queryKey: ["store-offers", store],
    queryFn: () => listStoreOffers(String(store)),
    enabled,
    staleTime: 60_000,
  });
  return { enabled, offers: enabled ? query.data ?? [] : [], loading: enabled && query.isLoading, error: query.isError };
}
