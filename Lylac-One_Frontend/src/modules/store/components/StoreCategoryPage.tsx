"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import { storePaths } from "@/lib/storeSlug";
import { listProducts } from "@/modules/medicine/services/medicine.service";
import { useCategories } from "@/shared/hooks/useCatalog";
import { categoryTree, findCategory } from "../lib/categoryTree";
import { assetUrl } from "../lib/typedLink";
import { StoreImage } from "./StoreImage";
import { useStoreShell } from "./StoreShell";
import { StorePager, StoreProductGrid } from "./StoreProductGrid";
import { StoreState } from "./StoreState";
import { FilterBar } from "./FilterBar";
import { EMPTY_LIST_QUERY, hasFilters, listQueryHref, listQueryParams, withListQuery, type ListQuery } from "../lib/listQuery";
import { useT } from "@/i18n/LanguageProvider";

export const CATEGORY_PAGE_SIZE = 24;

// One category of the store's catalogue, page by page (plan module 4.4).
export function StoreCategoryPage({
  categoryId,
  query = EMPTY_LIST_QUERY,
}: {
  categoryId: string;
  /** Filters, sort and page from the address (customer frontend Phase 1). */
  query?: ListQuery;
}) {
  const t = useT();
  const router = useRouter();
  // The route names the category; a category in the address is not used here.
  const list: ListQuery = { ...query, category: "" };
  const page = list.page;
  const { store, theme } = useStoreShell();
  const base = storePaths.category(store.slug, categoryId);
  const categories = useCategories(store.code);
  const category = findCategory(categoryTree(categories.data || []), Number(categoryId));
  const name = category?.name || null;
  const picture = assetUrl(category?.image);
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
  const title = name || t("Category");

  return (
    <main className="container py-8">
      <nav aria-label={t("Breadcrumb")} className="text-sm text-muted-foreground mb-4">
        <Link href={storePaths.home(store.slug)} className="hover:underline">
          {store.name}
        </Link>{" "}
        / <span className="text-foreground">{title}</span>
      </nav>
      <div className="flex items-center gap-4 mb-1">
        {picture && (
          <StoreImage src={picture} alt="" className="h-16 w-16 shrink-0 rounded-xl object-cover" />
        )}
        <h1 className="text-2xl md:text-3xl font-extrabold">{title}</h1>
      </div>
      {category?.description && (
        <p className="text-sm text-muted-foreground mb-2 max-w-3xl whitespace-pre-line">{category.description}</p>
      )}
      {category && category.children.length > 0 && (
        <ul className="flex gap-2 overflow-x-auto no-scrollbar mb-3" aria-label={t("Inside {title}", { title })}>
          {category.children.map((child) => (
            <li key={child.id} className="shrink-0">
              <Link
                href={storePaths.category(store.slug, child.id)}
                className="inline-flex min-h-11 items-center rounded-full border border-border px-3 text-sm font-semibold"
              >
                {child.name}
              </Link>
            </li>
          ))}
        </ul>
      )}
      {products.data && (
        <p className="text-sm text-muted-foreground mb-6">
          {t(products.data.total === 1 ? "{total} product" : "{total} products", { total: products.data.total })}
        </p>
      )}
      <FilterBar query={list} base={base} total={products.data?.total} />
      {products.isError ? (
        <StoreState
          kind="error"
          theme={theme}
          title={t("We could not load this category.")}
          onRetry={() => products.refetch()}
        />
      ) : products.isLoading ? (
        <StoreState kind="loading" theme={theme} title={t("Loading products")} />
      ) : !products.data?.products.length ? (
        <StoreState
          kind="empty"
          theme={theme}
          title={
            page > 1
              ? t("There are no more products in this category.")
              : hasFilters(list)
                ? t("No products in this category match these filters.")
                : t("No products in this category yet.")
          }
          action={{
            label: page > 1 ? t("First page") : hasFilters(list) ? t("Clear filters") : t("Back to {name}", { name: store.name }),
            onClick: () =>
              router.push(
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
          <StoreProductGrid items={products.data.products} listActions />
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
