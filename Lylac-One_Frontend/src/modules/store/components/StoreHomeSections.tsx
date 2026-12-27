"use client";

import Link from "next/link";
import { useQueries } from "@tanstack/react-query";
import { medicineApi } from "@/services";
import { usePersistedState } from "@/shared/hooks/usePersistedState";
import { useProducts } from "@/shared/hooks/useCatalog";
import { storePaths } from "@/lib/storeSlug";
import { useSavedProducts } from "@/modules/saved/hooks/useSavedProducts";
import { readRefs, RECENT_KEY } from "@/modules/saved/lib/savedItems";
import type { NormalizedCategory, NormalizedProduct } from "@/modules/medicine/services/medicine.service";
import { StoreProductGrid } from "./StoreProductGrid";
import { useStoreShell } from "./StoreShell";
import { useT } from "@/i18n/LanguageProvider";

// How many categories get their own row on the home page, and how many products each shows.
export const HOME_CATEGORY_SECTIONS = 3;
export const HOME_SECTION_SIZE = 5;

const rowParams = (store: string, category: NormalizedCategory) => ({
  store,
  category: String(category.id),
  count: HOME_SECTION_SIZE,
});

/**
 * Whether the home page's category rows already show all of the given products, so that a
 * second list of them adds nothing. Shares the rows' queries, so nothing is read twice.
 */
export function useCategoryCoverage(store: string, categories: NormalizedCategory[], products: NormalizedProduct[]) {
  const rows = useQueries({
    queries: categories.slice(0, HOME_CATEGORY_SECTIONS).map((category) => ({
      queryKey: ["products", rowParams(store, category)],
      queryFn: () => medicineApi.listProducts(rowParams(store, category)),
      staleTime: 60_000,
    })),
  });
  const shown = new Set(rows.flatMap((row) => (row.data?.products || []).map((product) => product.id)));
  return {
    pending: rows.some((row) => row.isLoading),
    covered: products.length > 0 && products.every((product) => shown.has(product.id)),
  };
}

function CategoryRow({ category }: { category: NormalizedCategory }) {
  const t = useT();
  const { store, theme } = useStoreShell();
  const products = useProducts(rowParams(store.code, category));
  // An empty or unreadable category gets no row; its own page says what happened.
  const items = products.data?.products || [];
  if (!items.length) return null;
  return (
    <section className="container mt-12" aria-labelledby={`home-category-${category.id}`}>
      <div className="flex items-baseline justify-between gap-3 mb-4">
        <h2 id={`home-category-${category.id}`} className="text-xl md:text-2xl font-extrabold tracking-tight">
          {category.name}
        </h2>
        <Link
          href={storePaths.category(store.slug, category.id)}
          className="text-sm font-semibold whitespace-nowrap"
          style={{ color: theme.primary }}
        >
          {t("View all")}<span className="sr-only"> {category.name}</span>
        </Link>
      </div>
      <StoreProductGrid items={items} />
    </section>
  );
}

// What this visitor opened at this pharmacy. Other pharmacies' products never show here.
export function RecentlyViewed({ limit = HOME_SECTION_SIZE }: { limit?: number } = {}) {
  const t = useT();
  const { store } = useStoreShell();
  const [saved] = usePersistedState<unknown>(RECENT_KEY, []);
  const refs = readRefs(saved)
    .filter((ref) => ref.storeCode === store.code)
    .slice(0, limit);
  const { products } = useSavedProducts(refs);
  if (!products.length) return null;
  return (
    <section className="container mt-12" aria-labelledby="home-recent">
      <h2 id="home-recent" className="text-xl md:text-2xl font-extrabold tracking-tight mb-4">
        {t("Recently viewed")}
      </h2>
      <StoreProductGrid items={products} />
    </section>
  );
}

export function StoreHomeSections({ categories }: { categories: NormalizedCategory[] }) {
  return (
    <>
      {categories.slice(0, HOME_CATEGORY_SECTIONS).map((category) => (
        <CategoryRow key={category.id} category={category} />
      ))}
      <RecentlyViewed />
    </>
  );
}
