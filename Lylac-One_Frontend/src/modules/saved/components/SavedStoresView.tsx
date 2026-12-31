"use client";

import Link from "next/link";
import { useQueries } from "@tanstack/react-query";
import { Heart, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useT } from "@/i18n/LanguageProvider";
import { storePaths } from "@/lib/storeSlug";
import { Header } from "@/modules/customer/components/SettingsView";
import { StoreState } from "@/modules/store/components/StoreState";
import { getStore } from "@/modules/store/services/store.service";
import { useSavedStores } from "../hooks/useSavedStores";
import type { ListedStore } from "../services/savedStores.service";

/** The pharmacies the shopper saved, each opening its store (brand site plan, module 6.6). */
export function SavedStoresView({ onBack, onFindPharmacy }: { onBack: () => void; onFindPharmacy: () => void }) {
  const t = useT();
  const saved = useSavedStores();
  // Signed out, the device knows only the codes; the names come from the store pages' own data.
  const onDevice = useQueries({
    queries: (saved.account ? [] : saved.codes).map((code) => ({ queryKey: ["store", code], queryFn: () => getStore(code), staleTime: 60_000 })),
  });
  const stores: ListedStore[] = saved.account
    ? saved.stores
    : onDevice.flatMap(({ data }) =>
        data ? [{ code: data.code, name: data.name, slug: data.slug, city: null, address: data.address || null, acceptingOrders: data.acceptingOrders }] : [],
      );

  let body;
  if (saved.loading || onDevice.some((query) => query.isPending)) body = <StoreState kind="loading" title={t("Loading your saved pharmacies")} />;
  else if (saved.failed) body = <StoreState kind="error" title={t("Your saved pharmacies could not be loaded")} onRetry={saved.retry} />;
  else if (stores.length === 0) {
    body = (
      <div className="py-16 text-center">
        <Heart aria-hidden className="mx-auto h-10 w-10 text-muted-foreground" />
        <h2 className="mt-3 text-lg font-bold">{t("No saved pharmacies yet")}</h2>
        <p className="mt-1 text-sm text-muted-foreground">{t("Open a pharmacy and choose \"Save pharmacy\".")}</p>
        <Button className="mt-4 rounded-full" onClick={onFindPharmacy}>{t("Find a pharmacy")}</Button>
      </div>
    );
  } else {
    body = (
      <ul className="divide-y overflow-hidden rounded-xl border bg-card">
        {stores.map((store) => (
          <li key={store.code} className="flex items-center gap-3 p-4">
            <div className="min-w-0 flex-1">
              <Link href={storePaths.home(store.slug || store.code.toLowerCase())} className="font-semibold hover:underline">{store.name}</Link>
              {(store.address || store.city) && (
                <p className="truncate text-sm text-muted-foreground">
                  {/* the device's address already ends with the city */}
                  {[store.address, store.city].filter(Boolean).join(", ")}
                </p>
              )}
              {!store.acceptingOrders && <p className="text-sm">{t("This pharmacy is not accepting orders right now")}</p>}
            </div>
            <button
              type="button"
              aria-label={t("Remove {name}", { name: store.name })}
              onClick={() => saved.toggle(store)}
              className="rounded-full p-3 text-muted-foreground hover:bg-muted"
            >
              <Trash2 aria-hidden className="h-4 w-4" />
            </button>
          </li>
        ))}
      </ul>
    );
  }
  return (
    <div className="pb-24 md:pb-8">
      <Header title={t("Saved pharmacies")} onBack={onBack} />
      <div className="container max-w-2xl py-4">
        {!saved.account && stores.length > 0 && (
          <p className="mb-3 text-sm text-muted-foreground">{t("These are saved on this device only. Sign in to keep them on your account.")}</p>
        )}
        {body}
      </div>
    </div>
  );
}
