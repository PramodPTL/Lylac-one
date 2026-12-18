// Which store an API call is for (plan module 2.4, interim until platform-wide accounts, ADR 0004).
//
// Before this module only catalog paths got ?store=, so sign-in, registration, profile and
// order calls silently used the backend's DEFAULT store even when the shopper was on another
// store's page. Now every /api/vN call carries a store:
//   1. the store the caller passed (params.store),
//   2. for signed-in customer calls (/auth/...), the store the account signed in to,
//   3. otherwise the store the shopper is looking at,
//   4. otherwise the configured NEXT_PUBLIC_STORE_CODE (required for production builds, plan 0.2).

const VIEWING_KEY = "lylac-viewing-store";
const ACCOUNT_KEY = "lylac-account-store";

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

/** The store the signed-in customer's account belongs to. Cleared on sign-out with the other lylac-* keys. */
export const accountStore = {
  get: () => read(local, ACCOUNT_KEY),
  set: (code: string | null | undefined) => write(local, ACCOUNT_KEY, code ? code.toUpperCase() : null),
};

const API_PATH = /^\/api\/v\d+\//;
const SIGNED_IN_CUSTOMER_PATH = /^\/api\/v\d+\/auth\//;

/**
 * The store to send with a call, or undefined when the call needs none (not an API path, or the
 * caller already chose one). Pure, so the order of the rules above can be tested.
 */
export function storeForRequest(
  url: string | undefined,
  explicitStore: string | undefined,
  ctx: { account: string | null; viewing: string | null; configured: string | undefined },
): string | undefined {
  if (!url || !API_PATH.test(url) || explicitStore) return undefined;
  if (SIGNED_IN_CUSTOMER_PATH.test(url) && ctx.account) return ctx.account;
  return ctx.viewing || ctx.configured || undefined;
}

/** The store a sign-in or registration made now would belong to. */
export function storeForNewSession(configured: string | undefined): string | undefined {
  return viewingStore.get() || configured || undefined;
}
