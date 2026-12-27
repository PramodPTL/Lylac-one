"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Header } from "@/modules/customer/components/SettingsView";
import { StoreState } from "@/modules/store/components/StoreState";
import { useRecentShops } from "../hooks/useRecentShops";
import { ShopHistoryCard } from "./ShopHistoryCard";
import { useT } from "@/i18n/LanguageProvider";

/** Every recently visited shop, a page at a time. */
export function RecentShopsView({
  onBack,
  onOpenStore,
}: {
  onBack: () => void;
  onOpenStore: (slug: string) => void;
}) {
  const t = useT();
  const [page, setPage] = useState(0);
  const { shops, totalPages, isLoading, isError, refetch } = useRecentShops(page);
  // The history can shrink under the page being shown.
  if (!isLoading && !isError && page > 0 && page >= totalPages) setPage(Math.max(0, totalPages - 1));

  return (
    <div className="pb-24 md:pb-8">
      <Header title={t("Recently visited shops")} onBack={onBack} />
      <div className="container py-4">
        {isLoading ? (
          <StoreState kind="loading" title={t("Loading your recent shops")} />
        ) : isError ? (
          <StoreState kind="error" title={t("We could not load your recent shops.")} onRetry={refetch} />
        ) : shops.length === 0 ? (
          <StoreState kind="empty" title={t("No shops visited yet.")} />
        ) : (
          <>
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              {shops.map((shop) => (
                <ShopHistoryCard key={shop.storeId} shop={shop} onOpenStore={onOpenStore} />
              ))}
            </div>
            {totalPages > 1 && (
              <div className="mt-6 flex items-center justify-center gap-4">
                <Button variant="outline" className="rounded-full" disabled={page === 0} onClick={() => setPage(page - 1)}>
                  {t("Previous")}
                </Button>
                <span className="text-sm text-muted-foreground">
                  {t("Page {number} of {totalPages}", { number: page + 1, totalPages })}
                </span>
                <Button
                  variant="outline"
                  className="rounded-full"
                  disabled={page + 1 >= totalPages}
                  onClick={() => setPage(page + 1)}
                >
                  {t("Next")}
                </Button>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  );
}
