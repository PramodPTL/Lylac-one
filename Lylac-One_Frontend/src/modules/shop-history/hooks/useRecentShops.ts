"use client";

// The recently visited shops to show (ADR 0025): the account's when signed in, else this
// device's. The two are never mixed.
import { useMemo, useState, useSyncExternalStore } from "react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import type { ShopStatus } from "@/types/api";
import {
  getServerSnapshot,
  getSnapshot,
  parseGuestHistory,
  removeIfNotNewer,
  subscribe,
} from "../lib/guestHistory";
import { getShopCards, listShopHistory } from "../services/shopHistory.service";

export const RECENT_SHOPS_PAGE_SIZE = 5;

export interface RecentShop {
  storeId: number;
  storeName?: string | null;
  slug?: string | null;
  logo?: string | null;
  status: ShopStatus;
  /** ISO 8601 from the account, epoch milliseconds from the device. */
  lastInteractionAt: string | number;
}

const uniqueByStore = (shops: RecentShop[]) => [...new Map(shops.map((shop) => [shop.storeId, shop])).values()];

/** Cards for the guest's codes; shops the server no longer offers are forgotten. */
async function fetchCards(codes: string[]) {
  const sentAt = Date.now();
  const cards = await getShopCards(codes);
  const offered = new Set(cards.map((card) => card.storeCode.toUpperCase()));
  codes.filter((code) => !offered.has(code)).forEach((code) => removeIfNotNewer(code, sentAt));
  return cards;
}

/** `page` starts at 0. */
export function useRecentShops(page = 0) {
  const { token } = useAuth();
  // Null until the page has read storage, so the server's HTML and the first render agree.
  const raw = useSyncExternalStore(subscribe, getSnapshot, getServerSnapshot);
  const [openedAt] = useState(Date.now);
  const entries = useMemo(() => parseGuestHistory(raw, openedAt), [raw, openedAt]);
  const codes = useMemo(() => entries.map((entry) => entry.storeCode).sort(), [entries]);

  const account = useQuery({
    queryKey: ["shop-history", token, page],
    queryFn: () => listShopHistory(page, RECENT_SHOPS_PAGE_SIZE),
    enabled: !!token,
    refetchOnMount: "always",
    // The last page stays while the next loads, but never another session's.
    placeholderData: (previous, query) => (query?.queryKey[1] === token ? previous : undefined),
  });

  const cards = useQuery({
    queryKey: ["shop-cards", codes],
    queryFn: () => fetchCards(codes),
    enabled: raw !== null && !token && codes.length > 0,
    staleTime: 0,
    placeholderData: keepPreviousData,
  });

  if (token) {
    return {
      shops: uniqueByStore(account.data?.items ?? []),
      totalPages: account.data?.totalPages ?? 0,
      isLoading: account.isPending,
      isError: account.isError && !account.data,
      refetch: () => void account.refetch(),
    };
  }

  // With nothing stored, the previous answer must not be shown.
  const byCode = new Map((entries.length ? cards.data ?? [] : []).map((card) => [card.storeCode.toUpperCase(), card]));
  const all = uniqueByStore(
    entries.flatMap((entry) => {
      const card = byCode.get(entry.storeCode);
      return card ? [{ ...card, lastInteractionAt: entry.lastInteractionAt }] : [];
    }),
  );
  return {
    shops: all.slice(page * RECENT_SHOPS_PAGE_SIZE, (page + 1) * RECENT_SHOPS_PAGE_SIZE),
    totalPages: Math.ceil(all.length / RECENT_SHOPS_PAGE_SIZE),
    isLoading: raw === null || (entries.length > 0 && cards.isPending),
    isError: entries.length > 0 && cards.isError && all.length === 0,
    refetch: () => void cards.refetch(),
  };
}
