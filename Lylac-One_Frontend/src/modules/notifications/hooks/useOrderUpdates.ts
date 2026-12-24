"use client";

import { useSyncExternalStore } from "react";
import { useInfiniteQuery } from "@tanstack/react-query";
import { useAuth } from "@/modules/auth/AuthProvider";
import { listOrderEvents } from "../services/notifications.service";
import { nextSeen, readSeen, SEEN_KEY, unseenCount } from "../lib/unseen";

export const ORDER_UPDATES_PAGE = 20;

// The newest update seen, shared by every screen that shows it (the bell and the updates screen),
// written at once so it is kept even when the screen that marks it is closing.
const SEEN_EVENT = "lylac:order-updates-seen";
export const readStoredSeen = () => {
  if (typeof window === "undefined") return 0;
  try {
    return readSeen(window.localStorage.getItem(SEEN_KEY));
  } catch {
    return 0;
  }
};
const subscribeSeen = (listener: () => void) => {
  const onStorage = (event: StorageEvent) => (event.key === null || event.key === SEEN_KEY) && listener();
  window.addEventListener(SEEN_EVENT, listener);
  window.addEventListener("storage", onStorage);
  return () => {
    window.removeEventListener(SEEN_EVENT, listener);
    window.removeEventListener("storage", onStorage);
  };
};
function storeSeen(value: number) {
  try {
    window.localStorage.setItem(SEEN_KEY, String(value));
  } catch {
    // Storage that is full or blocked only means the updates show as new again.
  }
  window.dispatchEvent(new Event(SEEN_EVENT));
}

/** The signed-in customer's order updates, page by page, and how many are new on this device. */
export function useOrderUpdates() {
  const { isAuthed, token } = useAuth();
  const seen = useSyncExternalStore(subscribeSeen, readStoredSeen, () => 0);
  const query = useInfiniteQuery({
    queryKey: ["order-updates", token],
    queryFn: ({ pageParam }) => listOrderEvents(pageParam, ORDER_UPDATES_PAGE),
    initialPageParam: 0,
    getNextPageParam: (last, pages) => (pages.length < (last.totalPages ?? 0) ? pages.length : undefined),
    enabled: isAuthed,
    staleTime: 60_000,
  });
  const events = (query.data?.pages || []).flatMap((page) => page.items || []);
  return {
    isAuthed,
    events,
    seen,
    unseen: unseenCount(events, seen),
    loading: query.isPending && isAuthed,
    failed: query.isError,
    retry: () => query.refetch(),
    hasMore: Boolean(query.hasNextPage),
    loadMore: () => query.fetchNextPage(),
    loadingMore: query.isFetchingNextPage,
    markSeen: () => {
      const next = nextSeen(events, readStoredSeen());
      if (next > readStoredSeen()) storeSeen(next);
    },
  };
}
