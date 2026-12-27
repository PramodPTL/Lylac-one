"use client";

import { useInfiniteQuery } from "@tanstack/react-query";
import { medicineApi } from "@/services";
import { SEARCH_PAGE, searchApiFilters, type SearchState } from "../lib/searchQuery";

/**
 * The marketplace search, one page of products at a time from the API (ADR 0050). The store is part
 * of the key, so another pharmacy's cached list is never shown (and then added to this pharmacy's cart).
 */
export function useProductSearch(store: string, state: SearchState) {
  const filters = searchApiFilters(state);
  const query = useInfiniteQuery({
    queryKey: ["product-search", store, filters],
    queryFn: ({ pageParam }) => medicineApi.listProducts({ store, page: pageParam, count: SEARCH_PAGE, ...filters }),
    initialPageParam: 0,
    getNextPageParam: (last, pages) => (pages.length < (last?.totalPages ?? 0) ? pages.length : undefined),
    enabled: Boolean(filters.name),
    staleTime: 60_000,
  });
  const pages = query.data?.pages || [];
  return {
    products: pages.flatMap((page) => page?.products || []),
    total: pages[0]?.total ?? 0,
    isLoading: query.isLoading,
    isError: query.isError,
    hasMore: Boolean(query.hasNextPage),
    loadingMore: query.isFetchingNextPage,
    more: () => query.fetchNextPage(),
    refetch: () => query.refetch(),
  };
}
