"use client";
import { useState } from "react";
import { ArrowLeft, MapPin } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { StoreCard } from "@/modules/store/components/Cards";
import { StoreState } from "@/modules/store/components/StoreState";
import { useNearbyStores } from "@/hooks/useCatalog";
import type { PickedLocation } from "@/modules/marketplace/location";
import { useT } from "@/i18n/LanguageProvider";

type AllPharmaciesViewProps = {
  location: PickedLocation | null;
  onBack: () => void;
  onOpenStore: (slug: string) => void;
  onPickLocation: () => void;
};

// Every pharmacy near the chosen location, from the same nearby search as the home page
// (plan module 7.5 found this list still showed the built-in sample pharmacies).
export function AllPharmaciesView({ location, onBack, onOpenStore, onPickLocation }: AllPharmaciesViewProps) {
  const t = useT();
  const [q, setQ] = useState("");
  const [sort, setSort] = useState<"distance" | "name">("distance");
  const nearby = useNearbyStores(location);
  const pharmacies = (nearby.data ?? [])
    .filter((p) => !q || p.name.toLowerCase().includes(q.toLowerCase()))
    // The nearby search already lists the nearest first.
    .sort((a, b) => (sort === "name" ? a.name.localeCompare(b.name) : 0));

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
        title={q ? t("No pharmacy matches your search") : t("No pharmacy near {label} has joined yet", { label: t(location.label) })}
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
