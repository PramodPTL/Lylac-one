"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { SlidersHorizontal, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Sheet, SheetContent, SheetHeader, SheetTitle, SheetTrigger } from "@/components/ui/sheet";
import { useCategories, useManufacturers } from "@/shared/hooks/useCatalog";
import type { ReadableCategory } from "@/types/api";
import {
  EMPTY_LIST_QUERY,
  hasFilters,
  listQueryHref,
  priceRangeError,
  PRODUCT_SORTS,
  SORT_LABELS,
  withListQuery,
  type ListQuery,
  type ProductSortValue,
} from "../lib/listQuery";
import { useStoreShell } from "./StoreShell";
import { useT } from "@/i18n/LanguageProvider";

type Option = { id: string; name: string };

function useBrandOptions(storeCode: string): Option[] {
  const manufacturers = useManufacturers(storeCode);
  return (manufacturers.data || []).flatMap((entry) =>
    entry.id == null ? [] : [{ id: String(entry.id), name: entry.name || entry.code || String(entry.id) }],
  );
}

function useCategoryOptions(storeCode: string, enabled: boolean): Option[] {
  // Shared with the category page's own read (same query key), so this adds no request there.
  const categories = useCategories(storeCode);
  if (!enabled) return [];
  const options: Option[] = [];
  const walk = (entries: ReadableCategory[], depth: number) => {
    for (const entry of entries) {
      if (entry.id == null) continue;
      const name = entry.description?.name || entry.code || String(entry.id);
      options.push({ id: String(entry.id), name: `${"  ".repeat(depth)}${name}` });
      walk(entry.children || [], depth + 1);
    }
  };
  for (const top of categories.data || []) {
    if (top.id == null) continue;
    options.push({ id: String(top.id), name: top.name || String(top.id) });
    walk(top.children || [], 1);
  }
  return options;
}

const selectClass = "h-10 rounded-full border bg-background px-3 text-sm";

/** The sort control: "Recommended" keeps the store's own order. */
export function SortSelect({ value, onChange }: { value: ProductSortValue | ""; onChange: (sort: ProductSortValue | "") => void }) {
  const t = useT();
  return (
    <label className="inline-flex items-center gap-2 text-sm">
      <span className="font-semibold">{t("Sort")}</span>
      <select
        className={selectClass}
        value={value}
        onChange={(event) => onChange(event.target.value as ProductSortValue | "")}
      >
        <option value="">{t(SORT_LABELS[""])}</option>
        {PRODUCT_SORTS.map((sort) => (
          <option key={sort} value={sort}>
            {t(SORT_LABELS[sort])}
          </option>
        ))}
      </select>
    </label>
  );
}

function PriceRange({
  query,
  onApply,
  idPrefix,
}: {
  query: ListQuery;
  onApply: (min: number | null, max: number | null) => void;
  /** The bar and the phone sheet each render the fields, so their ids differ. */
  idPrefix: string;
}) {
  const t = useT();
  const [min, setMin] = useState(query.minPrice === null ? "" : String(query.minPrice));
  const [max, setMax] = useState(query.maxPrice === null ? "" : String(query.maxPrice));
  const error = priceRangeError(min, max);
  return (
    <form
      className="flex flex-wrap items-end gap-2 text-sm"
      onSubmit={(event) => {
        event.preventDefault();
        if (error) return;
        onApply(min.trim() === "" ? null : Number(min), max.trim() === "" ? null : Number(max));
      }}
    >
      <fieldset className="flex items-end gap-2">
        <legend className="font-semibold mb-1">{t("Price (₹)")}</legend>
        <label className="sr-only" htmlFor={`${idPrefix}-min-price`}>{t("Lowest price")}</label>
        <input
          id={`${idPrefix}-min-price`}
          inputMode="decimal"
          placeholder={t("Min")}
          className="h-10 w-24 rounded-full border bg-background px-3"
          value={min}
          onChange={(event) => setMin(event.target.value)}
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? `${idPrefix}-price-error` : undefined}
        />
        <span aria-hidden>{t("to")}</span>
        <label className="sr-only" htmlFor={`${idPrefix}-max-price`}>{t("Highest price")}</label>
        <input
          id={`${idPrefix}-max-price`}
          inputMode="decimal"
          placeholder={t("Max")}
          className="h-10 w-24 rounded-full border bg-background px-3"
          value={max}
          onChange={(event) => setMax(event.target.value)}
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? `${idPrefix}-price-error` : undefined}
        />
      </fieldset>
      <Button type="submit" variant="outline" size="sm" className="rounded-full h-10" disabled={Boolean(error)}>
        {t("Apply price")}
      </Button>
      {error && (
        <p id={`${idPrefix}-price-error`} role="alert" className="w-full text-xs text-destructive">
          {t(error)}
        </p>
      )}
    </form>
  );
}

function FilterFields({
  query,
  brands,
  categories,
  go,
  idPrefix,
}: {
  query: ListQuery;
  brands: Option[];
  categories: Option[];
  go: (patch: Partial<ListQuery>) => void;
  idPrefix: string;
}) {
  const t = useT();
  return (
    <div className="flex flex-col md:flex-row md:flex-wrap md:items-end gap-4">
      {categories.length > 0 && (
        <label className="inline-flex items-center gap-2 text-sm">
          <span className="font-semibold">{t("Category")}</span>
          <select className={selectClass} value={query.category} onChange={(event) => go({ category: event.target.value })}>
            <option value="">{t("All categories")}</option>
            {categories.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </select>
        </label>
      )}
      {brands.length > 0 && (
        <label className="inline-flex items-center gap-2 text-sm">
          <span className="font-semibold">{t("Brand")}</span>
          <select className={selectClass} value={query.brand} onChange={(event) => go({ brand: event.target.value })}>
            <option value="">{t("All brands")}</option>
            {brands.map((brand) => (
              <option key={brand.id} value={brand.id}>
                {brand.name}
              </option>
            ))}
          </select>
        </label>
      )}
      {/* A new range in the address (a chip removed, Clear all) starts the inputs afresh. */}
      <PriceRange key={`${query.minPrice}-${query.maxPrice}`} query={query} idPrefix={idPrefix} onApply={(minPrice, maxPrice) => go({ minPrice, maxPrice })} />
      <label className="inline-flex items-center gap-2 text-sm h-10">
        <input
          type="checkbox"
          className="h-4 w-4"
          checked={query.inStock}
          onChange={(event) => go({ inStock: event.target.checked })}
        />
        <span className="font-semibold">{t("In stock only")}</span>
      </label>
    </div>
  );
}

function ActiveFilters({
  query,
  brands,
  categories,
  go,
  clear,
}: {
  query: ListQuery;
  brands: Option[];
  categories: Option[];
  go: (patch: Partial<ListQuery>) => void;
  clear: () => void;
}) {
  const t = useT();
  if (!hasFilters(query)) return null;
  const chips: { key: string; label: string; remove: Partial<ListQuery> }[] = [];
  if (query.category) {
    const name = categories.find((entry) => entry.id === query.category)?.name.trim() || t("Category");
    chips.push({ key: "category", label: name, remove: { category: "" } });
  }
  if (query.brand) {
    const name = brands.find((entry) => entry.id === query.brand)?.name || t("Brand");
    chips.push({ key: "brand", label: name, remove: { brand: "" } });
  }
  if (query.minPrice !== null || query.maxPrice !== null) {
    const label =
      query.minPrice !== null && query.maxPrice !== null
        ? t("₹{minPrice} to ₹{maxPrice}", { minPrice: query.minPrice, maxPrice: query.maxPrice })
        : query.minPrice !== null
          ? t("From ₹{minPrice}", { minPrice: query.minPrice })
          : t("Up to ₹{maxPrice}", { maxPrice: query.maxPrice });
    chips.push({ key: "price", label, remove: { minPrice: null, maxPrice: null } });
  }
  if (query.inStock) chips.push({ key: "stock", label: t("In stock"), remove: { inStock: false } });
  return (
    <div className="flex flex-wrap items-center gap-2 text-sm" aria-label={t("Active filters")}>
      {chips.map((chip) => (
        <button
          key={chip.key}
          type="button"
          className="inline-flex items-center gap-1 rounded-full border px-3 py-1"
          onClick={() => go(chip.remove)}
          aria-label={t("Remove filter {label}", { label: chip.label })}
        >
          {chip.label}
          <X className="w-3 h-3" aria-hidden />
        </button>
      ))}
      <button type="button" className="underline text-muted-foreground" onClick={clear}>
        {t("Clear all")}
      </button>
    </div>
  );
}

/**
 * Filters and sort of a store list (customer frontend Phase 1, 1.2 and 1.3). Every change is a
 * new address, so reload, back and shared links restore the list. On phones the filters open in
 * a sheet; sort stays beside the result count.
 */
export function FilterBar({
  query,
  base,
  showCategory = false,
  total,
}: {
  query: ListQuery;
  /** The list's address without filter parameters (keeps others such as ?q=). */
  base: string;
  showCategory?: boolean;
  total?: number;
}) {
  const t = useT();
  const router = useRouter();
  const { store } = useStoreShell();
  const brands = useBrandOptions(store.code);
  const categories = useCategoryOptions(store.code, showCategory);
  const [sheetOpen, setSheetOpen] = useState(false);
  const go = (patch: Partial<ListQuery>) => router.push(listQueryHref(base, withListQuery(query, patch)));
  const clear = () =>
    router.push(listQueryHref(base, { ...EMPTY_LIST_QUERY, sort: query.sort }));

  return (
    <div className="mb-6 space-y-3">
      <div className="hidden md:block">
        <FilterFields query={query} brands={brands} categories={categories} go={go} idPrefix="filter-bar" />
      </div>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="md:hidden">
          <Sheet open={sheetOpen} onOpenChange={setSheetOpen}>
            <SheetTrigger asChild>
              <Button variant="outline" size="sm" className="rounded-full h-10">
                <SlidersHorizontal className="w-4 h-4 mr-1" aria-hidden />
                {t("Filters")}
              </Button>
            </SheetTrigger>
            <SheetContent side="bottom" className="max-h-[85vh] overflow-y-auto">
              <SheetHeader>
                <SheetTitle>{t("Filters")}</SheetTitle>
              </SheetHeader>
              <div className="mt-4 space-y-4">
                <FilterFields query={query} brands={brands} categories={categories} go={go} idPrefix="filter-sheet" />
                <Button type="button" className="w-full rounded-full" onClick={() => setSheetOpen(false)}>
                  {typeof total === "number" ? t(total === 1 ? "Show {total} product" : "Show {total} products", { total }) : t("Show products")}
                </Button>
              </div>
            </SheetContent>
          </Sheet>
        </div>
        <SortSelect value={query.sort} onChange={(sort) => go({ sort })} />
      </div>
      <ActiveFilters query={query} brands={brands} categories={categories} go={go} clear={clear} />
    </div>
  );
}
