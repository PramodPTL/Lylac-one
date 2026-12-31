"use client";

import { useEffect } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import { storePaths } from "@/lib/storeSlug";
import { listProducts } from "@/modules/medicine/services/medicine.service";
import { useStoreShell } from "./StoreShell";
import { StorePager, StoreProductGrid } from "./StoreProductGrid";
import { StoreState } from "./StoreState";
import { whatsappHref } from "../lib/typedLink";
import { FilterBar } from "./FilterBar";
import { EMPTY_LIST_QUERY, hasFilters, listQueryHref, listQueryParams, withListQuery, type ListQuery } from "../lib/listQuery";
import { usePersistedState } from "@/shared/hooks/usePersistedState";
import { readRecentSearches, RECENT_SEARCHES_KEY, rememberSearch } from "@/modules/search/lib/recentSearches";
import { track } from "@/modules/analytics/lib/events";
import { useT } from "@/i18n/LanguageProvider";

export const SEARCH_PAGE_SIZE = 24;

// Every match for a search in this store, page by page (plan module 4.5).
export function StoreSearchPage({ query, list = EMPTY_LIST_QUERY }: { query: string; list?: ListQuery }) {
  const t = useT();
  const router = useRouter();
  const { store, theme, brand } = useStoreShell();
  const term = query.trim();
  const page = list.page;
  const base = storePaths.search(store.slug, term);
  // This browser's searches at this pharmacy only.
  const [saved, setSaved] = usePersistedState<unknown>(`${RECENT_SEARCHES_KEY}:${store.code}`, []);
  useEffect(() => {
    if (term) setSaved((current: unknown) => rememberSearch(current, term));
  }, [term, setSaved]);
  const recent = readRecentSearches(saved).filter((entry) => entry.toLowerCase() !== term.toLowerCase());
  const results = useQuery({
    queryKey: ["store-search-page", store.code, term, list],
    queryFn: () =>
      listProducts({
        ...listQueryParams(list),
        store: store.code,
        name: term,
        count: SEARCH_PAGE_SIZE,
      }),
    // A brand alone (from "More from <brand>" on a product page, 5.7) lists that brand's products.
    enabled: term.length > 0 || Boolean(list.brand),
    staleTime: 60_000,
  });
  // a search is counted once its first page answers; the server keeps the words only when they
  // name one of the store's products, categories or brands (storefront plan R6)
  const total = results.data?.total;
  useEffect(() => {
    if (!term || page > 1 || typeof total !== "number") return;
    track(store.code, "SEARCH", term);
    if (total === 0) track(store.code, "SEARCH_NO_RESULT");
  }, [term, total, page, store.code]);
  const hrefFor = (next: number) => listQueryHref(base, withListQuery(list, { page: next }));

  return (
    <main className="container py-8">
      <h1 className="text-2xl md:text-3xl font-extrabold mb-1">
        {term ? t("Results for \"{term}\"", { term }) : list.brand ? t("Products by brand at {name}", { name: store.name }) : t("Search {name}", { name: store.name })}
      </h1>
      {recent.length > 0 && (
        <div className="my-3 flex flex-wrap items-center gap-2 text-sm">
          <span className="text-muted-foreground">{t("Recent searches:")}</span>
          {recent.map((entry) => (
            <Link key={entry} href={storePaths.search(store.slug, entry)} className="rounded-full border px-3 py-1">
              {entry}
            </Link>
          ))}
          <button type="button" className="underline text-muted-foreground" onClick={() => setSaved([])}>
            {t("Clear")}
          </button>
        </div>
      )}
      {(term || list.brand) && <FilterBar query={list} base={base} showCategory total={results.data?.total} />}
      {!term && !list.brand ? (
        <p className="text-sm text-muted-foreground">{t("Type a medicine or product name in the search box above.")}</p>
      ) : results.isError ? (
        <StoreState kind="error" theme={theme} title={t("Search is not available right now.")} onRetry={() => results.refetch()} />
      ) : results.isLoading ? (
        <StoreState kind="loading" theme={theme} title={t("Searching this store")} />
      ) : !results.data?.products.length ? (
        <StoreState
          kind="empty"
          theme={theme}
          title={
            term
              ? t(hasFilters(list) ? "No products at {name} match \"{term}\" with these filters." : "No products at {name} match \"{term}\".", { name: store.name, term })
              : t("No products at {name} match these filters.", { name: store.name })
          }
          action={
            hasFilters(list)
              ? {
                  label: t("Clear filters"),
                  onClick: () => router.push(listQueryHref(base, { ...EMPTY_LIST_QUERY, sort: list.sort })),
                }
              : undefined
          }
        />
      ) : null}
      {/* Nothing found: other ways on, the shopper's own words go to the pharmacy only if they tap (§8.5). */}
      {(term || list.brand) && !results.isError && !results.isLoading && results.data && !results.data.products.length && (
        <div className="mt-4 flex flex-wrap justify-center gap-3 text-sm">
          <Link
            href={storePaths.categories(store.slug)}
            className="inline-flex h-11 items-center rounded-full border px-5 font-semibold"
            style={{ borderColor: theme.primary, color: theme.primary }}
          >
            {t("Browse all categories")}
          </Link>
          {brand.whatsapp && term && (
            <a
              href={whatsappHref(brand.whatsapp, store.name, `Hello ${store.name}, do you have ${term}?`)}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex h-11 items-center rounded-full border px-5 font-semibold"
            >
              {t("Ask on WhatsApp")}<span className="sr-only"> {t("(opens WhatsApp)")}</span>
            </a>
          )}
        </div>
      )}
      {!term && !list.brand ? null : results.isError || results.isLoading || !results.data?.products.length ? null : (
        <>
          <p className="text-sm text-muted-foreground mb-6">
            {t(results.data.total === 1 ? "{total} product at {name}" : "{total} products at {name}", { total: results.data.total, name: store.name })}
          </p>
          <StoreProductGrid items={results.data.products} listActions />
          <StorePager page={page} totalPages={results.data.totalPages} hrefFor={hrefFor} />
        </>
      )}
    </main>
  );
}
