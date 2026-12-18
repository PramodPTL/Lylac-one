"use client";

import { useQuery } from "@tanstack/react-query";
import { storePaths } from "@/lib/storeSlug";
import { listProducts } from "@/modules/medicine/services/medicine.service";
import { useStoreShell } from "./StoreShell";
import { StorePager, StoreProductGrid } from "./StoreProductGrid";
import { StoreState } from "./StoreState";

export const SEARCH_PAGE_SIZE = 24;

// Every match for a search in this store, page by page (plan module 4.5).
export function StoreSearchPage({ query, page }: { query: string; page: number }) {
  const { store, theme } = useStoreShell();
  const term = query.trim();
  const results = useQuery({
    queryKey: ["store-search-page", store.code, term, page],
    queryFn: () => listProducts({ store: store.code, name: term, page: page - 1, count: SEARCH_PAGE_SIZE }),
    enabled: term.length > 0,
    staleTime: 60_000,
  });
  const hrefFor = (next: number) => {
    const base = storePaths.search(store.slug, term);
    return next > 1 ? `${base}${base.includes("?") ? "&" : "?"}page=${next}` : base;
  };

  return (
    <main className="container py-8">
      <h1 className="text-2xl md:text-3xl font-extrabold mb-1">
        {term ? `Results for "${term}"` : `Search ${store.name}`}
      </h1>
      {!term ? (
        <p className="text-sm text-muted-foreground">Type a medicine or product name in the search box above.</p>
      ) : results.isError ? (
        <StoreState kind="error" theme={theme} title="Search is not available right now." onRetry={() => results.refetch()} />
      ) : results.isLoading ? (
        <StoreState kind="loading" theme={theme} title="Searching this store" />
      ) : !results.data?.products.length ? (
        <StoreState kind="empty" theme={theme} title={`No products at ${store.name} match "${term}".`} />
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
