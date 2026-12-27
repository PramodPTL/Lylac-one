"use client";

import { useEffect, useState } from "react";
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
  addressPage,
  onPageChange,
}: {
  onBack: () => void;
  onOpenStore: (slug: string) => void;
  /** The page in the address, counted from 1 (ADR 0050); the screen keeps its own page without it. */
  addressPage?: number;
  /** Called with the page to show (from 1), to put it in the address. */
  onPageChange?: (page: number) => void;
}) {
  const t = useT();
  const [ownPage, setOwnPage] = useState(0);
  const page = addressPage !== undefined ? Math.max(0, addressPage - 1) : ownPage;
  const setPage = (next: number) => (onPageChange ? onPageChange(next + 1) : setOwnPage(next));
  const { shops, totalPages, isLoading, isError, refetch } = useRecentShops(page);
  // The history can shrink under the page being shown.
  const lastPage = Math.max(0, totalPages - 1);
  const pastTheEnd = !isLoading && !isError && page > 0 && page >= totalPages;
  if (pastTheEnd && !onPageChange) setOwnPage(lastPage);
  useEffect(() => {
    // the address names a page that no longer exists: move it to the last one
    if (pastTheEnd && onPageChange) onPageChange(lastPage + 1);
    // eslint-disable-next-line react-hooks/exhaustive-deps -- onPageChange changes on every render of the app
  }, [pastTheEnd, lastPage]);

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
