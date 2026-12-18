import axios, { AxiosError } from "axios";
import { isCredentialsCall, parseCookieSession, tokenExpiry, type CookieSession } from "@/modules/auth/session";
import type { AuthenticationResponse } from "@/types/api";
import { storeForRequest, viewingStore } from "@/lib/storeContext";

export const API_BASE =
  process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";
export const STORE_CODE = process.env.NEXT_PUBLIC_STORE_CODE || "DEFAULT";

const api = axios.create({
  baseURL: API_BASE,
  timeout: 20000,
  headers: { "Content-Type": "application/json", Accept: "application/json" },
});

// Token helpers (client-side only)
export const tokenStore = {
  get: () =>
    typeof window !== "undefined"
      ? window.localStorage.getItem("lylac-token")
      : null,
  set: (t: string) => {
    if (typeof window !== "undefined")
      window.localStorage.setItem("lylac-token", t);
  },
  clear: () => {
    if (typeof window !== "undefined")
      window.localStorage.removeItem("lylac-token");
  },
};

/**
 * True when the customer session is an httpOnly cookie set by the API (ADR 0024). Needs the
 * storefront and the API under one parent domain, with LYLAC_SESSION_COOKIE_DOMAIN set on the
 * API; until then the token stays in localStorage (ADR 0010).
 */
export const usesCookieSession = () => process.env.NEXT_PUBLIC_SESSION_COOKIE === "true";

const COOKIE_SESSION_KEY = "lylac-session";

/** Cookie session: the CSRF token and the end time; the token itself never reaches the page. */
export const cookieSessionStore = {
  get: (): CookieSession | null =>
    typeof window !== "undefined" ? parseCookieSession(window.localStorage.getItem(COOKIE_SESSION_KEY)) : null,
  set: (session: CookieSession) => {
    if (typeof window !== "undefined") window.localStorage.setItem(COOKIE_SESSION_KEY, JSON.stringify(session));
  },
  clear: () => {
    if (typeof window !== "undefined") window.localStorage.removeItem(COOKIE_SESSION_KEY);
  },
};

/** The customer's sign-in in whichever form this storefront uses. */
export const sessionStore = {
  /** The localStorage key that changes when another tab signs in or out. */
  storageKey: () => (usesCookieSession() ? COOKIE_SESSION_KEY : "lylac-token"),
  /** A value that changes with each new session, or null when signed out. */
  current: (): string | null => (usesCookieSession() ? (cookieSessionStore.get()?.csrf ?? null) : tokenStore.get()),
  /** When the session ends, in epoch milliseconds, or null. */
  expires: (): number | null =>
    usesCookieSession() ? (cookieSessionStore.get()?.expires ?? null) : tokenExpiry(tokenStore.get()),
  /** Keeps what a sign-in, sign-up or refresh answered. */
  save: (response: AuthenticationResponse | null | undefined) => {
    if (usesCookieSession()) {
      if (response?.csrfToken && typeof response.expires === "number") {
        cookieSessionStore.set({ csrf: response.csrfToken, expires: response.expires });
      }
    } else if (response?.token) {
      tokenStore.set(response.token);
    }
  },
  clear: () => {
    tokenStore.clear();
    cookieSessionStore.clear();
  },
};

// Attach the session and the store the call is for (plan module 2.4, see lib/storeContext.ts).
api.interceptors.request.use((config) => {
  if (usesCookieSession()) {
    // The browser sends the httpOnly cookie; calls that change data also need the CSRF token.
    config.withCredentials = true;
    config.headers["X-Session"] = "cookie";
    const csrf = cookieSessionStore.get()?.csrf;
    if (csrf) config.headers["X-CSRF-Token"] = csrf;
  } else {
    const token = tokenStore.get();
    if (token) config.headers.Authorization = `Bearer ${token}`;
  }
  const store = storeForRequest(config.url, config.params?.store, {
    viewing: viewingStore.get(),
    configured: STORE_CODE,
  });
  if (store) config.params = { ...(config.params || {}), store };
  return config;
});

/** Every rejected API call rejects with this shape (see the response interceptor). */
export interface ApiError {
  status?: number;
  message: string;
  data?: unknown;
  isNetwork: boolean;
}

export function isApiError(value: unknown): value is ApiError {
  return typeof value === "object" && value !== null && "isNetwork" in value && "message" in value;
}

// Response interceptor — normalize errors
api.interceptors.response.use(
  (res) => res,
  (err: AxiosError<{ message?: string } | undefined>) => {
    const status = err?.response?.status;
    const msg =
      err?.response?.data?.message || err?.message || "Something went wrong";
    const normalized: ApiError = {
      status,
      message: msg,
      data: err?.response?.data,
      isNetwork: !err?.response,
    };
    // A 401 ends the session only when the call carried the session (token or CSRF token). A 401 from login or
    // register means wrong credentials, and AuthProvider shows that instead (plan module 2.1).
    const sentToken = Boolean(err?.config?.headers?.Authorization || err?.config?.headers?.["X-CSRF-Token"]);
    if (status === 401 && sentToken && !isCredentialsCall(err?.config?.url) && typeof window !== "undefined") {
      sessionStore.clear();
      window.dispatchEvent(new CustomEvent("lylac:unauthorized"));
    }
    return Promise.reject(normalized);
  },
);

// Fix image URLs coming from backend (localhost) -> point to API host
export function fixImageUrl(url: string | null | undefined): string | null {
  if (!url) return null;
  return url.replace(/http:\/\/localhost:8080/gi, API_BASE);
}

export default api;
