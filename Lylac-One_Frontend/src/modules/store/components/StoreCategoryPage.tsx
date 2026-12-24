"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { storePaths } from "@/lib/storeSlug";
import { listProducts, type NormalizedCategory } from "@/modules/medicine/services/medicine.service";
import type { ReadableCategory } from "@/types/api";
import { useCategories } from "@/shared/hooks/useCatalog";
import { useStoreShell } from "./StoreShell";
import { StorePager, StoreProductGrid } from "./StoreProductGrid";
import { StoreState } from "./StoreState";
import { FilterBar } from "./FilterBar";
import { EMPTY_LIST_QUERY, hasFilters, listQueryHref, listQueryParams, withListQuery, type ListQuery } from "../lib/listQuery";

export const CATEGORY_PAGE_SIZE = 24;

/** The name of a category anywhere in the store's tree, or null. */
function categoryName(categories: NormalizedCategory[], id: string): string | null {
  const top = categories.find((entry) => String(entry.id) === id);
  if (top) return top.name ?? null;
  const queue: ReadableCategory[] = categories.flatMap((entry) => entry.children);
  while (queue.length) {
    const entry = queue.shift()!;
    if (String(entry.id) === id) return entry.description?.name || entry.code || null;
    queue.push(...(entry.children || []));
  }
  return null;
}

// One category of the store's catalogue, page by page (plan module 4.4).
export function StoreCategoryPage({
  categoryId,
  query = EMPTY_LIST_QUERY,
}: {
  categoryId: string;
  /** Filters, sort and page from the address (customer frontend Phase 1). */
  query?: ListQuery;
}) {
  // The route names the category; a category in the address is not used here.
  const list: ListQuery = { ...query, category: "" };
  const page = list.page;
  const { store, theme } = useStoreShell();
  const base = storePaths.category(store.slug, categoryId);
  const categories = useCategories(store.code);
  const name = categoryName(categories.data || [], categoryId);
  const products = useQuery({
    queryKey: ["store-category", store.code, categoryId, list],
    // The API counts pages from 0 (listQueryParams converts).
    queryFn: () =>
      listProducts({
        ...listQueryParams(list),
        store: store.code,
        category: categoryId,
        count: CATEGORY_PAGE_SIZE,
      }),
    staleTime: 60_000,
  });
  const title = name || "Category";

  return (
    <main className="container py-8">
      <nav aria-label="Breadcrumb" className="text-sm text-muted-foreground mb-4">
        <Link href={storePaths.home(store.slug)} className="hover:underline">
          {store.name}
        </Link>{" "}
        / <span className="text-foreground">{title}</span>
      </nav>
      <h1 className="text-2xl md:text-3xl font-extrabold mb-1">{title}</h1>
      {products.data && (
        <p className="text-sm text-muted-foreground mb-6">
          {products.data.total} {products.data.total === 1 ? "product" : "products"}
        </p>
      )}
      <FilterBar query={list} base={base} total={products.data?.total} />
      {products.isError ? (
        <StoreState
          kind="error"
          theme={theme}
          title="We could not load this category."
          onRetry={() => products.refetch()}
        />
      ) : products.isLoading ? (
        <StoreState kind="loading" theme={theme} title="Loading products" />
      ) : !products.data?.products.length ? (
        <StoreState
          kind="empty"
          theme={theme}
          title={
            page > 1
              ? "There are no more products in this category."
              : hasFilters(list)
                ? "No products in this category match these filters."
                : "No products in this category yet."
          }
          action={{
            label: page > 1 ? "First page" : hasFilters(list) ? "Clear filters" : `Back to ${store.name}`,
            onClick: () =>
              window.location.assign(
                page > 1
                  ? listQueryHref(base, withListQuery(list, { page: 1 }))
                  : hasFilters(list)
                    ? listQueryHref(base, { ...EMPTY_LIST_QUERY, sort: list.sort })
                    : storePaths.home(store.slug),
              ),
          }}
        />
      ) : (
        <>
          <StoreProductGrid items={products.data.products} />
          <StorePager
            page={page}
            totalPages={products.data.totalPages}
            hrefFor={(next) => listQueryHref(base, withListQuery(list, { page: next }))}
          />
        </>
      )}
    </main>
  );
}
