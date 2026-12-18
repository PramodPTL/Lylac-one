// Session rules for the customer token (plan module 2.1). Pure functions, so they can be tested
// without a browser; AuthProvider wires them to state, timers and storage.

/** Refresh the token when less than this is left. Tokens last 7 days (jwt.expiration). */
export const REFRESH_WINDOW_MS = 24 * 60 * 60 * 1000;

/** localStorage keys that hold no personal data and survive sign-out. */
// The theme and the chosen location are device settings, not account data.
const KEPT_ON_SIGN_OUT = new Set(["lylac-theme", "lylac-location"]);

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
  const exp = tokenExpiry(token);
  if (exp === null || exp <= now) return null;
  return Math.max(0, exp - windowMs - now);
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
  if (error?.isNetwork) return "Can't reach the server. Check your connection and try again.";
  if (error?.status === 401) return "Invalid email or password.";
  return error?.message || "Sign-in failed. Please try again.";
}
