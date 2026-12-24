// Saved items: wishlist, compare and recently viewed (plan module 7.2, audit P2-3). Each entry is
// a reference to a real product, its id and the store whose catalogue it came from, so the
// screens load the product from the backend instead of looking it up in sample data.
// The lists stay in localStorage under their old keys; entries saved before this change (bare
// ids) are read as references with no store.

export type ProductId = string | number;

export interface SavedRef {
  id: ProductId;
  /** The store to load the product from; null loads it from the default store. */
  storeCode: string | null;
}

export const WISHLIST_KEY = "lylac-wishlist";
export const COMPARE_KEY = "lylac-compare";
export const RECENT_KEY = "lylac-recent";
export const COMPARE_MAX = 4;
/** Recently viewed stays on the device (decision D3): the 20 newest per store, 100 in all (Phase 2a, 2.4). */
export const RECENT_MAX = 100;
export const RECENT_PER_STORE = 20;

export const sameProduct = (a: ProductId, b: ProductId) => String(a) === String(b);

/** A saved list as read back from storage; anything unreadable is dropped. */
export function readRefs(raw: unknown): SavedRef[] {
  if (!Array.isArray(raw)) return [];
  const refs: SavedRef[] = [];
  for (const entry of raw) {
    if (typeof entry === "string" || typeof entry === "number") {
      if (String(entry).trim()) refs.push({ id: entry, storeCode: null });
    } else if (entry && typeof entry === "object" && "id" in entry) {
      const { id, storeCode } = entry as { id: unknown; storeCode?: unknown };
      if ((typeof id === "string" && id.trim()) || typeof id === "number") {
        refs.push({ id, storeCode: typeof storeCode === "string" && storeCode ? storeCode : null });
      }
    }
  }
  return refs.filter((ref, i) => refs.findIndex((other) => sameProduct(other.id, ref.id)) === i);
}

export const savedIds = (refs: SavedRef[]): ProductId[] => refs.map((ref) => ref.id);

export const hasProduct = (refs: SavedRef[], id: ProductId) => refs.some((ref) => sameProduct(ref.id, id));

export const removeProduct = (refs: SavedRef[], id: ProductId) => refs.filter((ref) => !sameProduct(ref.id, id));

/** Adds the product, or removes it when it is already saved. */
export function toggleProduct(refs: SavedRef[], ref: SavedRef): SavedRef[] {
  return hasProduct(refs, ref.id) ? removeProduct(refs, ref.id) : [...refs, ref];
}

/**
 * Puts the product first, keeping at most `perStore` entries of each store and `max` in all, so
 * browsing one pharmacy does not push out another's.
 */
export function addRecent(refs: SavedRef[], ref: SavedRef, max = RECENT_MAX, perStore = RECENT_PER_STORE): SavedRef[] {
  const seen = new Map<string, number>();
  const kept: SavedRef[] = [];
  for (const entry of [ref, ...removeProduct(refs, ref.id)]) {
    const key = (entry.storeCode || "").toUpperCase();
    const count = seen.get(key) ?? 0;
    if (count >= perStore) continue;
    seen.set(key, count + 1);
    kept.push(entry);
    if (kept.length >= max) break;
  }
  return kept;
}

/**
 * Records a viewed product straight into storage. Screens hold their own copies of the saved
 * lists, so writing from one of those copies could drop what another screen added.
 */
export function recordRecent(ref: SavedRef) {
  try {
    const raw = window.localStorage.getItem(RECENT_KEY);
    window.localStorage.setItem(RECENT_KEY, JSON.stringify(addRecent(readRefs(raw ? JSON.parse(raw) : []), ref)));
  } catch {
    // Storage that is full or blocked only loses the history.
  }
}

export type CompareResult = { refs: SavedRef[]; outcome: "added" | "already" | "full" };

export function addToCompareList(refs: SavedRef[], ref: SavedRef, max = COMPARE_MAX): CompareResult {
  if (hasProduct(refs, ref.id)) return { refs, outcome: "already" };
  if (refs.length >= max) return { refs, outcome: "full" };
  return { refs: [...refs, ref], outcome: "added" };
}

/** A product passed as an id or as a product with its store, as a reference. */
export function toRef(
  product: ProductId | { id?: ProductId | null; storeCode?: string | null },
  fallbackStore: string | null | undefined,
): SavedRef | null {
  if (typeof product === "string" || typeof product === "number") {
    return { id: product, storeCode: fallbackStore || null };
  }
  if (product?.id === undefined || product.id === null) return null;
  return { id: product.id, storeCode: product.storeCode || fallbackStore || null };
}

// Saved for later (customer frontend Phase 2a, 2.6): cart lines put aside, with their quantity.
// A guest keeps them on this device; a signed-in customer on the account (ADR 0042). The device
// list is imported into the account at sign-in (decision N2) and, like every lylac-* key, cleared
// at sign-out.
export const SAVED_LATER_KEY = "lylac-saved-for-later";

export interface LaterRef extends SavedRef {
  quantity: number;
}

export function readLaterRefs(raw: unknown): LaterRef[] {
  if (!Array.isArray(raw)) return [];
  const refs = readRefs(raw);
  return refs.map((ref) => {
    const entry = raw.find(
      (item) => item && typeof item === "object" && "id" in item && sameProduct((item as { id: ProductId }).id, ref.id),
    ) as { quantity?: unknown } | undefined;
    const quantity = typeof entry?.quantity === "number" && entry.quantity >= 1 ? Math.min(999, Math.floor(entry.quantity)) : 1;
    return { ...ref, quantity };
  });
}

/** Puts the line aside, replacing an earlier entry of the same product. */
export function addLater(refs: LaterRef[], ref: LaterRef): LaterRef[] {
  return [ref, ...refs.filter((other) => !sameProduct(other.id, ref.id))];
}

export const removeLater = (refs: LaterRef[], id: ProductId): LaterRef[] => refs.filter((ref) => !sameProduct(ref.id, id));
