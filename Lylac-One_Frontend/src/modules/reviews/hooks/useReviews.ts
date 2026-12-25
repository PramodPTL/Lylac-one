"use client";

import { useQuery } from "@tanstack/react-query";
import { useStorefrontFeatures } from "@/modules/offers/hooks/useOffers";
import { getStoreReviews } from "../services/reviews.service";

/** The pharmacy's reviews and rating, read only while reviews are switched on. */
export function useStoreReviews(store: string | null | undefined, count = 10) {
  const features = useStorefrontFeatures();
  const enabled = features.reviews && !!store;
  const query = useQuery({
    queryKey: ["store-reviews-list", store, count],
    queryFn: () => getStoreReviews(String(store), 0, count),
    enabled,
    staleTime: 60_000,
  });
  return { enabled, data: enabled ? query.data ?? null : null, loading: enabled && query.isLoading, error: query.isError };
}
