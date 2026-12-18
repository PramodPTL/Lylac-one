"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { storePaths } from "@/lib/storeSlug";
import { listProducts } from "@/modules/medicine/services/medicine.service";
import { useCategories } from "@/shared/hooks/useCatalog";
import { useStoreShell } from "./StoreShell";
import { StorePager, StoreProductGrid } from "./StoreProductGrid";
import { StoreState } from "./StoreState";

export const CATEGORY_PAGE_SIZE = 24;

// One category of the store's catalogue, page by page (plan module 4.4).
export function StoreCategoryPage({ categoryId, page }: { categoryId: string; page: number }) {
  const { store, theme } = useStoreShell();
  const categories = useCategories(store.code);
  const category = (categories.data || []).find((entry) => String(entry.id) === categoryId);
  const products = useQuery({
    queryKey: ["store-category", store.code, categoryId, page],
    // The API counts pages from 0.
    queryFn: () =>
      listProducts({ store: store.code, category: categoryId, page: page - 1, count: CATEGORY_PAGE_SIZE }),
    staleTime: 60_000,
  });
  const title = category?.name || "Category";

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
          title={page > 1 ? "There are no more products in this category." : "No products in this category yet."}
          action={{
            label: page > 1 ? "First page" : `Back to ${store.name}`,
            onClick: () =>
              window.location.assign(
                page > 1 ? storePaths.category(store.slug, categoryId) : storePaths.home(store.slug),
              ),
          }}
        />
      ) : (
        <>
          <StoreProductGrid items={products.data.products} />
          <StorePager
            page={page}
            totalPages={products.data.totalPages}
            hrefFor={(next) => storePaths.category(store.slug, categoryId, next)}
          />
        </>
      )}
    </main>
  );
}
