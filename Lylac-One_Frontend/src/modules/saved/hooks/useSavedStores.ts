"use client";

// The pharmacies a shopper saved (brand site plan, module 6.6). Signed out, they stay on this device
// as before; signed in, they are on the account, and the device's list moves there once. Use the hook
// once on a page: each use keeps its own copy of the device's list.

import { useEffect } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { isApiError } from "@/lib/api";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { usePersistedState } from "@/shared/hooks/usePersistedState";
import { useT } from "@/i18n/LanguageProvider";
import { listSavedStores, removeSavedStore, saveStore, type ListedStore } from "../services/savedStores.service";

export const SAVED_STORES_KEY = "lylac-saved-stores";
const QUERY_KEY = ["saved-stores"] as const;
/** The device's list holds the store page's ids: "live-" and the store code. */
const DEVICE_PREFIX = "live-";

const deviceCodes = (value: unknown): string[] =>
  (Array.isArray(value) ? value : [])
    .filter((id): id is string => typeof id === "string" && id.startsWith(DEVICE_PREFIX))
    .map((id) => id.slice(DEVICE_PREFIX.length));

/** One move per sign-in, however many screens use the list. */
let moving: Promise<void> | null = null;

/** Forget the module guard (tests, and a new sign-in after a sign-out). */
export function resetMoveGuard() {
  moving = null;
}

/** Saves each pharmacy of the device's list on the account, then clears the device's list. */
export async function moveDeviceStores(): Promise<void> {
  let codes: string[] = [];
  try {
    codes = deviceCodes(JSON.parse(window.localStorage.getItem(SAVED_STORES_KEY) ?? "[]"));
  } catch {
    // nothing usable is stored
  }
  for (const code of codes) {
    try {
      await saveStore(code);
    } catch (error) {
      // 404: the pharmacy is gone. 409: the account's list is full. Neither gets better by trying again.
      if (!isApiError(error) || (error.status !== 404 && error.status !== 409)) throw error;
    }
  }
  window.localStorage.removeItem(SAVED_STORES_KEY);
}

export interface SavedStoresApi {
  codes: string[];
  /** The pharmacies on the account; empty while signed out. */
  stores: ListedStore[];
  /** True while the list comes from the account. */
  account: boolean;
  loading: boolean;
  failed: boolean;
  retry: () => void;
  has: (code: string) => boolean;
  toggle: (store: { code: string } & Partial<ListedStore>) => void;
}

export function useSavedStores(): SavedStoresApi {
  const t = useT();
  const { isAuthed } = useAuth();
  const queryClient = useQueryClient();
  const [device, setDevice] = usePersistedState<unknown>(SAVED_STORES_KEY, []);

  useEffect(() => {
    if (!isAuthed) {
      moving = null;
      return;
    }
    moving ??= moveDeviceStores()
      // A first answer still on its way was asked for before the move; invalidating alone would keep it.
      .then(() => queryClient.cancelQueries({ queryKey: QUERY_KEY }))
      .then(() => queryClient.invalidateQueries({ queryKey: QUERY_KEY }))
      .catch(() => {
        // the device's list stays; the next sign-in tries again
        moving = null;
      });
    moving?.then(() => window.localStorage.getItem(SAVED_STORES_KEY) === null && setDevice([]));
    // eslint-disable-next-line react-hooks/exhaustive-deps -- setDevice only clears this screen's copy
  }, [isAuthed, queryClient]);

  const query = useQuery({ queryKey: QUERY_KEY, queryFn: listSavedStores, enabled: isAuthed });
  const change = useMutation({
    mutationFn: ({ store, add }: { store: ListedStore; add: boolean }) => (add ? saveStore(store.code) : removeSavedStore(store.code)),
    onMutate: async ({ store, add }) => {
      await queryClient.cancelQueries({ queryKey: QUERY_KEY });
      const before = queryClient.getQueryData<ListedStore[]>(QUERY_KEY);
      queryClient.setQueryData<ListedStore[]>(QUERY_KEY, (stores = []) =>
        add ? [store, ...stores] : stores.filter((saved) => saved.code !== store.code));
      return { before };
    },
    onSuccess: (_data, { add }) => {
      toast.success(add ? t("Saved to your pharmacies") : t("Removed from saved pharmacies"));
    },
    onError: (error, _change, context) => {
      queryClient.setQueryData(QUERY_KEY, context?.before);
      toast.error(
        isApiError(error) && error.status === 409
          ? t("You can save up to 100 pharmacies. Remove one first.")
          : t("Your saved pharmacies could not be changed."),
      );
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: QUERY_KEY }),
  });

  const stores = isAuthed ? query.data ?? [] : [];
  const codes = isAuthed ? stores.map((store) => store.code) : deviceCodes(device);
  const has = (code: string) => codes.includes(code);

  return {
    codes,
    stores,
    account: isAuthed,
    loading: isAuthed && query.isPending,
    failed: isAuthed && query.isError,
    retry: () => void query.refetch(),
    has,
    toggle: (store) => {
      const add = !has(store.code);
      if (isAuthed) {
        change.mutate({ add, store: { name: store.code, slug: "", city: null, address: null, acceptingOrders: true, ...store } });
        return;
      }
      const id = DEVICE_PREFIX + store.code;
      setDevice((current: unknown) => {
        const ids = deviceCodes(current).map((code) => DEVICE_PREFIX + code);
        return add ? [...ids.filter((saved) => saved !== id), id] : ids.filter((saved) => saved !== id);
      });
      toast.success(add ? t("Saved to your pharmacies") : t("Removed from saved pharmacies"));
    },
  };
}
