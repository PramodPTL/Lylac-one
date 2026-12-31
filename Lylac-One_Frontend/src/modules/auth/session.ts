import { msg } from "@/i18n/translate";

// Session rules for the customer token (plan module 2.1). Pure functions, so they can be tested
// without a browser; AuthProvider wires them to state, timers and storage.

/** Refresh the token when less than this is left. Tokens last 7 days (jwt.expiration). */
export const REFRESH_WINDOW_MS = 24 * 60 * 60 * 1000;

/** localStorage keys that are not account data and survive sign-out. */
// The theme and the chosen location are device settings. The shop history is the device's own
// signed-out history, which never enters an account (ADR 0025).
const KEPT_ON_SIGN_OUT = new Set(["lylac-theme", "lylac-location", "lylac-shop-history"]);

/** Expiry of a JWT in epoch milliseconds, or null when it can't be read. */
export function tokenExpiry(token: string | null | undefined): number | null {
  if (!token) return null;
  const part = token.split(".")[1];
  if (!part) return null;
  try {
    const json = atob(part.replace(/-/g, "+").replace(/_/g, "/").padEnd(Math.ceil(part.length / 4) * 4, "="));
    const exp = (JSON.parse(json) as { exp?: unknown }).exp;
    return typeof exp === "number" ? exp * 1000 : null;
  } catch {
    return null;
  }
}

/**
 * How long to wait before refreshing: 0 to refresh now, a positive delay to wait,
 * or null when the token is missing, unreadable or already expired (sign out instead).
 */
export function refreshDelay(token: string | null | undefined, now: number, windowMs = REFRESH_WINDOW_MS): number | null {
  return refreshDelayAt(tokenExpiry(token), now, windowMs);
}

/** The longest wait a browser timer can hold (about 24.8 days); a longer one would run at once. */
export const MAX_TIMER_MS = 2_147_483_647;

/** Like refreshDelay, from the session's end time in epoch milliseconds. */
export function refreshDelayAt(expires: number | null | undefined, now: number, windowMs = REFRESH_WINDOW_MS): number | null {
  if (expires == null || !Number.isFinite(expires) || expires <= now) return null;
  return Math.min(MAX_TIMER_MS, Math.max(0, expires - windowMs - now));
}

/**
 * A cookie session as the page keeps it (ADR 0024): the token is in an httpOnly cookie the page
 * cannot read, so the page keeps only the CSRF token and when the session ends.
 */
export interface CookieSession {
  csrf: string;
  expires: number;
}

/** Reads a stored cookie session, or null when there is none or it is unreadable. */
export function parseCookieSession(raw: string | null | undefined): CookieSession | null {
  if (!raw) return null;
  try {
    const value = JSON.parse(raw) as Partial<CookieSession>;
    return typeof value.csrf === "string" && value.csrf && typeof value.expires === "number"
      ? { csrf: value.csrf, expires: value.expires }
      : null;
  } catch {
    return null;
  }
}

/** Calls that send credentials: a 401 there means wrong credentials, not an expired session. */
export function isCredentialsCall(url: string | undefined): boolean {
  return /\/customer\/(login|register)\b/.test(url ?? "");
}

/** Removes the token and every cached customer item (cart, wishlist, recent items) from storage. */
export function clearSessionData(storage: Storage): void {
  const keys: string[] = [];
  for (let i = 0; i < storage.length; i++) {
    const key = storage.key(i);
    if (key && key.startsWith("lylac-") && !KEPT_ON_SIGN_OUT.has(key)) keys.push(key);
  }
  keys.forEach((key) => storage.removeItem(key));
}

/** Message for a failed sign-in. */
export function signInErrorMessage(error: { status?: number; isNetwork?: boolean; message?: string } | null | undefined): string {
  if (error?.isNetwork) return msg("Can't reach the server. Check your connection and try again.");
  if (error?.status === 401) return msg("Invalid email or password.");
  return error?.message || msg("Sign-in failed. Please try again.");
}

/** The message after sign-in when the account's carts changed what this device shows, or null. */
export function accountSyncMessage(result: { merged: number; reduced: string[]; added: number }): string | null {
  if (result.reduced.length) {
    return msg("Some quantities in your cart were lowered to what the pharmacy has in stock.");
  }
  if (result.merged || result.added) {
    return msg("Your cart now includes items saved on your account.");
  }
  return null;
}
