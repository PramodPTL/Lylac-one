"use client";

import { ErrorBlock, SectionHeader, SkeletonRow } from "@/modules/marketplace/components/HomeView";
import { useRecentShops } from "../hooks/useRecentShops";
import { ShopHistoryCard } from "./ShopHistoryCard";
import { useT } from "@/i18n/LanguageProvider";

/** The home page's latest shops; nothing at all when there is no history. */
export function RecentShopsSection({
  onOpenStore,
  onSeeAll,
}: {
  onOpenStore: (slug: string) => void;
  onSeeAll: () => void;
}) {
  const t = useT();
  const { shops, isLoading, isError, refetch } = useRecentShops();
  if (!isLoading && !isError && shops.length === 0) return null;
  return (
    <>
      <SectionHeader title={t("Recently visited shops")} subtitle={t("Pharmacies you have used")} onSeeAll={onSeeAll} />
      <section className="container" aria-label={t("Recently visited shops")}>
        {isLoading ? (
          <SkeletonRow count={4} />
        ) : isError ? (
          <ErrorBlock message={t("Couldn't load your recent shops")} onRetry={refetch} />
        ) : (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
            {shops.map((shop) => (
              <ShopHistoryCard key={shop.storeId} shop={shop} onOpenStore={onOpenStore} />
            ))}
          </div>
        )}
      </section>
    </>
  );
}
