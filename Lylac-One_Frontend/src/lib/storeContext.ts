// Which store an API call is for (plan modules 2.4 and 3.3, ADR 0017).
//
// Every /api/vN call carries a store:
//   1. the store the caller passed (params.store),
//   2. otherwise the store the shopper is looking at,
//   3. otherwise the configured NEXT_PUBLIC_STORE_CODE (required for production builds, plan 0.2).
//
// Since module 3.3 one customer account works at every store, so signed-in calls (/auth/...)
// follow the store being viewed like every other call: the cart, checkout and per-store order
// list are the viewed pharmacy's. Module 2.4 sent them to the store the account signed in to.

const VIEWING_KEY = "lylac-viewing-store";

function read(storage: () => Storage | undefined, key: string): string | null {
  try {
    return storage()?.getItem(key) ?? null;
  } catch {
    return null;
  }
}

function write(storage: () => Storage | undefined, key: string, value: string | null) {
  try {
    const s = storage();
    if (!s) return;
    if (value) s.setItem(key, value);
    else s.removeItem(key);
  } catch {
    // Storage can be unavailable (private mode); the configured store is used then.
  }
}

const session = () => (typeof window !== "undefined" ? window.sessionStorage : undefined);
const local = () => (typeof window !== "undefined" ? window.localStorage : undefined);

/** The store whose pages the shopper is on, for this tab. Set by the store page. */
export const viewingStore = {
  get: () => read(session, VIEWING_KEY),
  set: (code: string | null | undefined) => write(session, VIEWING_KEY, code ? code.toUpperCase() : null),
};

const API_PATH = /^\/api\/v\d+\//;

/**
 * The store to send with a call, or undefined when the call needs none (not an API path, or the
 * caller already chose one). Pure, so the order of the rules above can be tested.
 */
export function storeForRequest(
  url: string | undefined,
  explicitStore: string | undefined,
  ctx: { viewing: string | null; configured: string | undefined },
): string | undefined {
  if (!url || !API_PATH.test(url) || explicitStore) return undefined;
  return ctx.viewing || ctx.configured || undefined;
}

/** The store a registration made now would belong to: its home store (ADR 0017). */
export function storeForNewSession(configured: string | undefined): string | undefined {
  return viewingStore.get() || configured || undefined;
}
