"use client";

import { useEffect } from "react";
import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { storePaths } from "@/lib/storeSlug";
import { listProducts } from "@/modules/medicine/services/medicine.service";
import { useStoreShell } from "./StoreShell";
import { StorePager, StoreProductGrid } from "./StoreProductGrid";
import { StoreState } from "./StoreState";
import { BrandFilter, listHref } from "./BrandFilter";
import { usePersistedState } from "@/shared/hooks/usePersistedState";
import { readRecentSearches, RECENT_SEARCHES_KEY, rememberSearch } from "@/modules/search/lib/recentSearches";

export const SEARCH_PAGE_SIZE = 24;

// Every match for a search in this store, page by page (plan module 4.5).
export function StoreSearchPage({ query, page, brand = "" }: { query: string; page: number; brand?: string }) {
  const { store, theme } = useStoreShell();
  const term = query.trim();
  // This browser's searches at this pharmacy only.
  const [saved, setSaved] = usePersistedState<unknown>(`${RECENT_SEARCHES_KEY}:${store.code}`, []);
  useEffect(() => {
    if (term) setSaved((current: unknown) => rememberSearch(current, term));
  }, [term, setSaved]);
  const recent = readRecentSearches(saved).filter((entry) => entry.toLowerCase() !== term.toLowerCase());
  const results = useQuery({
    queryKey: ["store-search-page", store.code, term, brand, page],
    queryFn: () =>
      listProducts({
        store: store.code,
        name: term,
        manufacturer: brand || undefined,
        page: page - 1,
        count: SEARCH_PAGE_SIZE,
      }),
    enabled: term.length > 0,
    staleTime: 60_000,
  });
  const hrefFor = (next: number) => listHref(storePaths.search(store.slug, term), brand, next);

  return (
    <main className="container py-8">
      <h1 className="text-2xl md:text-3xl font-extrabold mb-1">
        {term ? `Results for "${term}"` : `Search ${store.name}`}
      </h1>
      {recent.length > 0 && (
        <div className="my-3 flex flex-wrap items-center gap-2 text-sm">
          <span className="text-muted-foreground">Recent searches:</span>
          {recent.map((entry) => (
            <Link key={entry} href={storePaths.search(store.slug, entry)} className="rounded-full border px-3 py-1">
              {entry}
            </Link>
          ))}
          <button type="button" className="underline text-muted-foreground" onClick={() => setSaved([])}>
            Clear
          </button>
        </div>
      )}
      {term && (
        <div>
          <BrandFilter value={brand} hrefFor={(next) => listHref(storePaths.search(store.slug, term), next)} />
        </div>
      )}
      {!term ? (
        <p className="text-sm text-muted-foreground">Type a medicine or product name in the search box above.</p>
      ) : results.isError ? (
        <StoreState kind="error" theme={theme} title="Search is not available right now." onRetry={() => results.refetch()} />
      ) : results.isLoading ? (
        <StoreState kind="loading" theme={theme} title="Searching this store" />
      ) : !results.data?.products.length ? (
        <StoreState kind="empty" theme={theme} title={`No products at ${store.name} match "${term}"${brand ? " for this brand" : ""}.`} />
      ) : (
        <>
          <p className="text-sm text-muted-foreground mb-6">
            {results.data.total} {results.data.total === 1 ? "product" : "products"} at {store.name}
          </p>
          <StoreProductGrid items={results.data.products} />
          <StorePager page={page} totalPages={results.data.totalPages} hrefFor={hrefFor} />
        </>
      )}
    </main>
  );
}
