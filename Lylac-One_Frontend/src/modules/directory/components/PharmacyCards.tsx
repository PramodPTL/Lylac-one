"use client";

import Link from "next/link";
import { useBrandT } from "@/modules/brand/i18n/BrandTextsProvider";
import { storePaths } from "@/lib/storeSlug";
import { SaveStoreButton } from "@/modules/saved/components/SaveStoreButton";
import { useSavedStores } from "@/modules/saved/hooks/useSavedStores";
import type { ListedStore } from "@/modules/saved/services/savedStores.service";

/** The listed pharmacies, each with its store link and a button to save it. */
export function PharmacyCards({ stores }: { stores: ListedStore[] }) {
  const b = useBrandT();
  const saved = useSavedStores();
  return (
    <ul className="mt-3 grid gap-4 md:grid-cols-2 lg:grid-cols-3">
      {stores.map((store) => (
        <li key={store.code} className="flex flex-col rounded-2xl border bg-card p-5">
          <h2 className="text-lg font-bold">
            <Link href={storePaths.home(store.slug)} className="hover:underline">{store.name}</Link>
          </h2>
          {(store.address || store.city) && (
            <p className="mt-1 text-sm text-muted-foreground">{[store.address, store.city].filter(Boolean).join(", ")}</p>
          )}
          {!store.acceptingOrders && <p className="mt-2 text-sm">{b("This pharmacy is not accepting orders right now")}</p>}
          <div className="mt-auto flex flex-wrap items-center gap-3 pt-4">
            <Link href={storePaths.home(store.slug)} className="inline-flex min-h-11 items-center rounded-full bg-primary px-5 text-sm font-semibold text-primary-foreground">
              {b("Open store")}<span className="sr-only">: {store.name}</span>
            </Link>
            <SaveStoreButton name={store.name} saved={saved.codes.includes(store.code)} onToggle={() => saved.toggle(store)} />
          </div>
        </li>
      ))}
    </ul>
  );
}
