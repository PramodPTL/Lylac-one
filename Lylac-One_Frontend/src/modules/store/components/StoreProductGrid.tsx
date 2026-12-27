"use client";

import { useState } from "react";
import { MedicineCard } from "./Cards";
import { useStoreShell } from "./StoreShell";
import { StoreQuickView } from "./StoreQuickView";
import { useStoreCompare } from "@/modules/product/hooks/useStoreCompare";
import { productSegment, storePaths } from "@/lib/storeSlug";
import type { NormalizedProduct } from "@/modules/medicine/services/medicine.service";
import { useT } from "@/i18n/LanguageProvider";
import { pagerItems } from "@/lib/pager";

/**
 * A grid of the store's products. Lists (the category and search pages) pass `listActions` for a
 * small "Compare" control and, on wide screens, "Quick view" (storefront plan §8.6); rows such as
 * related products leave them off.
 */
export function StoreProductGrid({ items, listActions = false }: { items: NormalizedProduct[]; listActions?: boolean }) {
  const { cart, wishlist, toggleWishlist, openMedicine, store, theme } = useStoreShell();
  const compare = useStoreCompare(store.code);
  const [quick, setQuick] = useState<NormalizedProduct | null>(null);
  return (
    <>
    <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-3">
      {items.map((medicine) => (
        <MedicineCard
          key={medicine.id}
          medicine={medicine}
          cartQty={cart.cartQty(medicine.id)}
          onAdd={() => cart.addToCart(medicine, 1)}
          onInc={() => cart.addToCart(medicine, 1)}
          onDec={() => cart.addToCart(medicine, -1)}
          onClick={() => openMedicine(medicine)}
          wishlisted={wishlist.includes(medicine.id)}
          onToggleWish={() => toggleWishlist(medicine.id)}
          {...(listActions
            ? {
                compared: compare.has(medicine.id),
                onToggleCompare: () => compare.toggle(medicine.id),
                onQuickView: () => setQuick(medicine),
              }
            : {})}
        />
      ))}
    </div>
    {listActions && (
      <StoreQuickView
        medicine={quick}
        onOpenChange={(open) => {
          if (!open) setQuick(null);
        }}
        productHref={quick ? storePaths.product(store.slug, productSegment(quick)) : "#"}
        onAdd={() => {
          if (quick) cart.addToCart(quick, 1);
        }}
        theme={theme}
      />
    )}
    </>
  );
}

// Previous and next links for a paged list. Pages are counted from 1 in the address.
export function StorePager({
  page,
  totalPages,
  hrefFor,
}: {
  page: number;
  totalPages: number;
  hrefFor: (page: number) => string;
}) {
  const t = useT();
  const { theme } = useStoreShell();
  if (totalPages <= 1) return null;
  const link = "min-w-10 px-3 h-10 inline-flex items-center justify-center rounded-full border text-sm font-semibold";
  const style = { borderColor: theme.primary, color: theme.primary };
  // numbered pages with the first and the last always shown (ADR 0050); plain links, so each page
  // has its own address for the back button, a shared link and search engines
  return (
    <nav aria-label={t("Pages")} className="mt-8 flex flex-wrap items-center justify-center gap-2">
      {page > 1 ? (
        <a href={hrefFor(page - 1)} rel="prev" className={link} style={style}>
          {t("Previous")}
        </a>
      ) : null}
      {pagerItems(page, totalPages).map((item, i) =>
        item === "gap" ? (
          <span key={`gap-${i}`} aria-hidden="true" className="px-1 text-muted-foreground">
            …
          </span>
        ) : item === page ? (
          <span
            key={item}
            aria-current="page"
            className={link}
            style={{ borderColor: theme.primary, background: theme.primary, color: theme.onPrimary }}
          >
            <span className="sr-only">{t("Page {page} of {totalPages}", { page, totalPages })}</span>
            <span aria-hidden="true">{item}</span>
          </span>
        ) : (
          <a key={item} href={hrefFor(item)} className={link} style={style} aria-label={t("Page {page}", { page: item })}>
            {item}
          </a>
        ),
      )}
      {page < totalPages ? (
        <a href={hrefFor(page + 1)} rel="next" className={link} style={style}>
          {t("Next")}
        </a>
      ) : null}
    </nav>
  );
}
