"use client";

import { useInfiniteQuery, useQuery } from "@tanstack/react-query";
import { useStorefrontFeatures } from "@/modules/offers/hooks/useOffers";
import { listReviewPage } from "@/modules/medicine/services/medicine.service";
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

/** Reviews a page holds when a shopper asks for more (the API allows up to 50). */
export const REVIEW_PAGE = 10;

/**
 * The pharmacy's reviews page by page, for "Show more reviews" (ADR 0050). Each press reads the next
 * page; the summary comes with every page.
 */
export function useStoreReviewPages(store: string | null | undefined) {
  const features = useStorefrontFeatures();
  const enabled = features.reviews && !!store;
  const query = useInfiniteQuery({
    queryKey: ["store-reviews-pages", store],
    queryFn: ({ pageParam }) => getStoreReviews(String(store), pageParam, REVIEW_PAGE),
    initialPageParam: 0,
    getNextPageParam: (last, pages) => (pages.length < (last.totalPages ?? 0) ? pages.length : undefined),
    enabled,
    staleTime: 60_000,
  });
  const pages = query.data?.pages || [];
  return {
    enabled,
    first: enabled ? pages[0] ?? null : null,
    reviews: pages.flatMap((page) => page.reviews),
    hasMore: Boolean(query.hasNextPage),
    loadingMore: query.isFetchingNextPage,
    error: query.isError,
    more: () => query.fetchNextPage(),
  };
}

/** A product's reviews page by page while reviews are switched on (ADR 0050). */
export function useProductReviewPages(productId: string, store: string) {
  const features = useStorefrontFeatures();
  const enabled = features.reviews && Boolean(productId);
  const query = useInfiniteQuery({
    queryKey: ["product-reviews-pages", store, productId],
    queryFn: ({ pageParam }) => listReviewPage(productId, store, pageParam, REVIEW_PAGE),
    initialPageParam: 0,
    getNextPageParam: (last, pages) => (pages.length * REVIEW_PAGE < last.total ? pages.length : undefined),
    enabled,
    staleTime: 60_000,
  });
  const pages = query.data?.pages || [];
  return {
    enabled,
    reviews: pages.flatMap((page) => page.reviews),
    total: pages[0]?.total ?? 0,
    hasMore: Boolean(query.hasNextPage),
    loadingMore: query.isFetchingNextPage,
    more: () => query.fetchNextPage(),
  };
}
