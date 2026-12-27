"use client";
import { useEffect, useState } from "react";
import { ArrowLeft, MapPin } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { StoreCard } from "@/modules/store/components/Cards";
import { StoreState } from "@/modules/store/components/StoreState";
import { useNearbyStorePages } from "@/hooks/useCatalog";
import type { PharmacyListQuery, PharmacySort } from "@/modules/marketplace/lib/pharmacyListQuery";
import type { PickedLocation } from "@/modules/marketplace/location";
import { useT } from "@/i18n/LanguageProvider";

type AllPharmaciesViewProps = {
  location: PickedLocation | null;
  onBack: () => void;
  onOpenStore: (slug: string) => void;
  onPickLocation: () => void;
  /** The search and order in the address when the screen opens. */
  initial?: PharmacyListQuery;
  /** Called when the search (once typing pauses) or the order changes, to keep them in the address. */
  onQueryChange?: (query: PharmacyListQuery) => void;
};

/** How long the typing pauses before the search is sent. */
const TYPING_PAUSE_MS = 300;

// Every pharmacy near the chosen location, from the same nearby search as the home page
// (plan module 7.5 found this list still showed the built-in sample pharmacies).
// The API pages, filters by name and sorts (ADR 0050); a page holds 20 pharmacies.
export function AllPharmaciesView({ location, onBack, onOpenStore, onPickLocation, initial, onQueryChange }: AllPharmaciesViewProps) {
  const t = useT();
  const [q, setQ] = useState(initial?.q ?? "");
  const [sentQ, setSentQ] = useState(initial?.q ?? "");
  const [sort, setSort] = useState<PharmacySort>(initial?.sort ?? "distance");
  useEffect(() => {
    const timer = setTimeout(() => setSentQ(q.trim()), TYPING_PAUSE_MS);
    return () => clearTimeout(timer);
  }, [q]);
  useEffect(() => {
    onQueryChange?.({ q: sentQ, sort });
    // eslint-disable-next-line react-hooks/exhaustive-deps -- the callback changes on every render of the app
  }, [sentQ, sort]);
  const nearby = useNearbyStorePages(location, sentQ, sort);
  const pharmacies = nearby.stores;

  let body;
  if (!location) {
    body = (
      <div className="py-10 text-center">
        <p className="text-sm text-muted-foreground">{t("Choose your area, or share your location, to see pharmacies near you.")}</p>
        <Button className="mt-3 rounded-full" onClick={onPickLocation}>
          <MapPin className="w-4 h-4 mr-2" /> {" "}{t("Choose location")}
        </Button>
      </div>
    );
  } else if (nearby.isLoading) {
    body = <StoreState kind="loading" title={t("Finding pharmacies near you")} />;
  } else if (nearby.isError) {
    body = <StoreState kind="error" title={t("Nearby pharmacies could not be loaded")} onRetry={() => nearby.refetch()} />;
  } else if (pharmacies.length === 0) {
    body = (
      <StoreState
        kind="empty"
        title={sentQ ? t("No pharmacy matches your search") : t("No pharmacy near {label} has joined yet", { label: t(location.label) })}
      />
    );
  } else {
    body = (
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-4">
        {pharmacies.map((p) => (
          <StoreCard key={p.id || p.slug} store={p} onClick={() => onOpenStore(p.slug || p.code)} />
        ))}
      </div>
    );
    if (nearby.hasMore) {
      body = (
        <>
          {body}
          <div className="mt-6 text-center">
            <Button variant="outline" className="rounded-full h-11" disabled={nearby.loadingMore} onClick={() => nearby.more()}>
              {nearby.loadingMore ? t("Loading...") : t("Show more pharmacies")}
            </Button>
          </div>
        </>
      );
    }
  }

  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button aria-label={t("Back")} onClick={onBack} className="p-2 -ml-2 rounded-full hover:bg-muted">
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold flex-1">{t("Nearby Pharmacies")}</h1>
        </div>
        <div className="container pb-3 flex gap-2">
          <Input
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder={t("Search pharmacies…")}
            aria-label={t("Search pharmacies")}
            className="h-10 rounded-full flex-1"
          />
          <select
            value={sort}
            onChange={(e) => setSort(e.target.value === "name" ? "name" : "distance")}
            aria-label={t("Sort pharmacies")}
            className="h-10 rounded-full px-3 border border-border bg-background text-sm"
          >
            <option value="distance">{t("Nearest")}</option>
            <option value="name">{t("Name")}</option>
          </select>
        </div>
      </div>
      <div className="container py-4">{body}</div>
    </div>
  );
}
