"use client";

// The wishlist and saved-for-later lists with one API for guests and signed-in customers
// (ADR 0042, customer frontend Phase 2a). Signed out, they live on this device as before; signed
// in, on the account, and the device lists are imported once (decisions D4 and N2) and cleared.

import { useEffect } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { STORE_CODE, isApiError } from "@/lib/api";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { usePersistedState } from "@/shared/hooks/usePersistedState";
import type { ReadableSavedProduct, SavedListType } from "@/types/api";
import {
  SAVED_LATER_KEY,
  WISHLIST_KEY,
  addLater,
  hasProduct,
  readLaterRefs,
  readRefs,
  removeLater,
  removeProduct,
  sameProduct,
  type LaterRef,
  type ProductId,
  type SavedRef,
} from "../lib/savedItems";
import { importSaved, listSaved, removeSaved, saveProduct, SAVED_LIST_MAX } from "../services/savedProducts.service";
import type { Translate } from "@/i18n/translate";
import { useT } from "@/i18n/LanguageProvider";

export const savedListKey = (list: SavedListType) => ["saved-products", list] as const;

/** One import per sign-in, however many screens use the lists. */
let importing: Promise<void> | null = null;

function readDevice(key: string): unknown {
  try {
    const raw = window.localStorage.getItem(key);
    return raw ? JSON.parse(raw) : [];
  } catch {
    return [];
  }
}

/** Imports the device lists into the account, then clears them; exported for tests. */
export async function importDeviceLists(): Promise<{ added: number }> {
  let added = 0;
  const wishlist = readRefs(readDevice(WISHLIST_KEY));
  const later = readLaterRefs(readDevice(SAVED_LATER_KEY));
  const item = (ref: SavedRef, quantity?: number) => ({
    productId: Number(ref.id),
    storeCode: ref.storeCode || STORE_CODE || "",
    ...(quantity ? { quantity } : {}),
  });
  const valid = (entry: { productId: number; storeCode: string }) => Number.isFinite(entry.productId) && !!entry.storeCode;
  if (wishlist.length > 0) {
    added += (await importSaved("WISHLIST", wishlist.map((ref) => item(ref)).filter(valid))).added;
    window.localStorage.removeItem(WISHLIST_KEY);
  }
  if (later.length > 0) {
    added += (await importSaved("SAVED_FOR_LATER", later.map((ref) => item(ref, ref.quantity)).filter(valid))).added;
    window.localStorage.removeItem(SAVED_LATER_KEY);
  }
  return { added };
}

/** Forget the module guard (tests, and a new sign-in after a sign-out). */
export function resetImportGuard() {
  importing = null;
}

function useImportOnSignIn(isAuthed: boolean, onImported: () => void) {
  const t = useT();
  const qc = useQueryClient();
  useEffect(() => {
    if (!isAuthed) {
      importing = null;
      return;
    }
    if (!importing) {
      importing = importDeviceLists()
        .then(async ({ added }) => {
          if (added > 0) {
            await qc.invalidateQueries({ queryKey: ["saved-products"] });
            toast.success(t(added === 1 ? "1 saved product moved to your account." : "{added} saved products moved to your account.", { added }));
          }
        })
        .catch(() => {
          // the device lists stay; the next sign-in tries again
          importing = null;
        });
    }
    importing?.then(onImported);
    // onImported only clears this screen's copy of the device lists
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isAuthed, qc]);
}

const refsOf = (items: ReadableSavedProduct[] | undefined): SavedRef[] =>
  (items ?? []).map((item) => ({ id: item.productId, storeCode: item.storeCode }));

function failure(error: unknown, fallback: string, t: Translate): string {
  if (isApiError(error) && error.status === 409) return t("A list can hold up to {count} products. Remove one first.", { count: SAVED_LIST_MAX });
  if (isApiError(error) && error.status === 404) return t("This product can no longer be saved.");
  return fallback;
}

export interface WishlistApi {
  refs: SavedRef[];
  /** True while the list comes from the account. */
  account: boolean;
  loading: boolean;
  toggle: (ref: SavedRef) => void;
  remove: (id: ProductId) => void;
}

export function useWishlist(): WishlistApi {
  const t = useT();
  const { isAuthed } = useAuth();
  const qc = useQueryClient();
  const [device, setDevice] = usePersistedState<unknown>(WISHLIST_KEY, []);
  useImportOnSignIn(isAuthed, () => setDevice([]));
  const server = useQuery({ queryKey: savedListKey("WISHLIST"), queryFn: () => listSaved("WISHLIST"), enabled: isAuthed });
  const change = useMutation({
    mutationFn: async ({ ref, add }: { ref: SavedRef; add: boolean }) =>
      add ? saveProduct("WISHLIST", ref.id, ref.storeCode || STORE_CODE || "") : removeSaved("WISHLIST", ref.id),
    onMutate: async ({ ref, add }) => {
      await qc.cancelQueries({ queryKey: savedListKey("WISHLIST") });
      const before = qc.getQueryData<ReadableSavedProduct[]>(savedListKey("WISHLIST"));
      qc.setQueryData<ReadableSavedProduct[]>(savedListKey("WISHLIST"), (items = []) =>
        add
          ? [{ productId: Number(ref.id), storeCode: ref.storeCode || STORE_CODE || "", list: "WISHLIST", quantity: 1, available: true }, ...items]
          : items.filter((item) => !sameProduct(item.productId, ref.id)),
      );
      return { before };
    },
    onError: (error, _vars, context) => {
      qc.setQueryData(savedListKey("WISHLIST"), context?.before);
      toast.error(failure(error, t("Your wishlist could not be changed."), t));
    },
    onSettled: () => qc.invalidateQueries({ queryKey: savedListKey("WISHLIST") }),
  });

  if (!isAuthed) {
    const refs = readRefs(device);
    return {
      refs,
      account: false,
      loading: false,
      toggle: (ref) => {
        const had = hasProduct(refs, ref.id);
        setDevice((current: unknown) => (hasProduct(readRefs(current), ref.id) ? removeProduct(readRefs(current), ref.id) : [...readRefs(current), ref]));
        toast.success(t(had ? "Removed from wishlist" : "Added to wishlist"));
      },
      remove: (id) => setDevice((current: unknown) => removeProduct(readRefs(current), id)),
    };
  }
  const refs = refsOf(server.data);
  return {
    refs,
    account: true,
    loading: server.isLoading,
    toggle: (ref) => {
      const add = !hasProduct(refs, ref.id);
      change.mutate({ ref, add }, { onSuccess: () => toast.success(t(add ? "Added to wishlist" : "Removed from wishlist")) });
    },
    remove: (id) => {
      const ref = refs.find((entry) => sameProduct(entry.id, id));
      if (ref) change.mutate({ ref, add: false });
    },
  };
}

export interface SavedForLaterApi {
  refs: LaterRef[];
  account: boolean;
  loading: boolean;
  /** Puts a line aside; resolves once it is saved, so the caller may then take it out of the cart. */
  save: (ref: LaterRef) => Promise<void>;
  remove: (id: ProductId) => Promise<void>;
}

export function useSavedForLater(): SavedForLaterApi {
  const t = useT();
  const { isAuthed } = useAuth();
  const qc = useQueryClient();
  const [device, setDevice] = usePersistedState<unknown>(SAVED_LATER_KEY, []);
  useImportOnSignIn(isAuthed, () => setDevice([]));
  const server = useQuery({
    queryKey: savedListKey("SAVED_FOR_LATER"),
    queryFn: () => listSaved("SAVED_FOR_LATER"),
    enabled: isAuthed,
  });
  if (!isAuthed) {
    return {
      refs: readLaterRefs(device),
      account: false,
      loading: false,
      save: async (ref) => setDevice((current: unknown) => addLater(readLaterRefs(current), ref)),
      remove: async (id) => setDevice((current: unknown) => removeLater(readLaterRefs(current), id)),
    };
  }
  return {
    refs: (server.data ?? []).map((item) => ({ id: item.productId, storeCode: item.storeCode, quantity: item.quantity })),
    account: true,
    loading: server.isLoading,
    save: async (ref) => {
      try {
        await saveProduct("SAVED_FOR_LATER", ref.id, ref.storeCode || STORE_CODE || "", ref.quantity);
      } catch (error) {
        throw new Error(failure(error, t("This item could not be saved for later."), t));
      } finally {
        await qc.invalidateQueries({ queryKey: savedListKey("SAVED_FOR_LATER") });
      }
    },
    remove: async (id) => {
      await removeSaved("SAVED_FOR_LATER", id);
      await qc.invalidateQueries({ queryKey: savedListKey("SAVED_FOR_LATER") });
    },
  };
}
