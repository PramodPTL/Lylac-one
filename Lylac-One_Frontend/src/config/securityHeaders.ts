/**
 * Lylac-One: browser security headers for the storefront (ADR 0010, plan module 1.4).
 *
 * The customer token lives in localStorage, so the Content Security Policy is the main guard
 * against an injected script reading it. Scripts may come only from this site, and inline
 * scripts only with the per-request nonce that src/proxy.ts creates ('strict-dynamic' lets
 * those scripts load Next.js chunks). Only this site may frame the storefront.
 *
 * Styles keep 'unsafe-inline' because the toast library and animations add style tags and
 * attributes at run time; ADR 0010 restricts scripts, not styles.
 */

/** Origin of the Lylac-One API the browser calls, from NEXT_PUBLIC_API_URL, or null. */
export function apiOrigin(apiUrl: string | undefined): string | null {
  if (!apiUrl?.trim()) return null;
  try {
    return new URL(apiUrl.trim()).origin;
  } catch {
    return null;
  }
}

export interface CspOptions {
  nonce: string;
  apiUrl?: string;
  /** next dev needs eval for React's debugging aids and a websocket for hot reload. */
  dev?: boolean;
}

export function contentSecurityPolicy({ nonce, apiUrl, dev = false }: CspOptions): string {
  const api = apiOrigin(apiUrl);
  const directives: Record<string, string[]> = {
    "default-src": ["'self'"],
    "script-src": ["'self'", `'nonce-${nonce}'`, "'strict-dynamic'", ...(dev ? ["'unsafe-eval'"] : [])],
    "style-src": ["'self'", "'unsafe-inline'", "https://fonts.googleapis.com"],
    "font-src": ["'self'", "data:", "https://fonts.gstatic.com"],
    // Product and store pictures come from the API's file storage and other https hosts.
    "img-src": ["'self'", "data:", "blob:", "https:", ...(api ? [api] : [])],
    "connect-src": ["'self'", ...(api ? [api] : []), ...(dev ? ["ws:", "wss:"] : [])],
    "object-src": ["'none'"],
    "base-uri": ["'self'"],
    "form-action": ["'self'"],
    "frame-ancestors": ["'self'"],
  };
  return Object.entries(directives)
    .map(([name, values]) => `${name} ${[...new Set(values)].join(" ")}`)
    .join("; ");
}

/** Headers for every storefront response, set in next.config.ts. */
export const STATIC_SECURITY_HEADERS: ReadonlyArray<{ key: string; value: string }> = [
  // For browsers that ignore CSP frame-ancestors.
  { key: "X-Frame-Options", value: "SAMEORIGIN" },
  { key: "X-Content-Type-Options", value: "nosniff" },
  { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
];

/** A fresh, unguessable nonce for one response. */
export function createNonce(): string {
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary);
}
