"use client";

import Link from "next/link";
import { storePaths } from "@/lib/storeSlug";
import { useStoreShell } from "@/modules/store/components/StoreShell";
import { StoreState } from "@/modules/store/components/StoreState";
import { useStoreOffers } from "../hooks/useOffers";
import { NOT_ON_PRESCRIPTION } from "../lib/offerText";
import { OffersList } from "./OffersList";

/** /<store>/offers: the store's live offers with their full terms (storefront plan §8.8). */
export function StoreOffersPage() {
  const { store, theme } = useStoreShell();
  const { enabled, offers, loading, error } = useStoreOffers(store.code);
  return (
    <main className="container py-8 max-w-5xl">
      <nav aria-label="Breadcrumb" className="text-sm text-muted-foreground mb-4">
        <Link href={storePaths.home(store.slug)} className="hover:underline">{store.name}</Link> /{" "}
        <span className="text-foreground">Offers</span>
      </nav>
      <h1 className="text-2xl md:text-3xl font-extrabold">Offers at {store.name}</h1>
      <p className="mt-2 text-sm text-muted-foreground">
        Type a code in your cart to use it. One code per order. {NOT_ON_PRESCRIPTION}
      </p>
      <div className="mt-6">
        {loading ? (
          <StoreState kind="loading" theme={theme} title="Loading offers" />
        ) : error ? (
          <StoreState kind="error" theme={theme} title="The offers could not be loaded" />
        ) : !enabled || offers.length === 0 ? (
          <p role="status" className="rounded-2xl border p-6 text-center">{store.name} has no offers right now.</p>
        ) : (
          <OffersList offers={offers} currency={store.currency} showTerms accent={theme.primary} storeCode={store.code} />
        )}
      </div>
    </main>
  );
}
