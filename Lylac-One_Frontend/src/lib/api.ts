import axios, { AxiosError } from "axios";
import { isCredentialsCall } from "@/modules/auth/session";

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

// Attach store code & JWT
api.interceptors.request.use((config) => {
  const token = tokenStore.get();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  // Attach store param to storefront endpoints (Shopizer requires ?store=CODE)
  const publicPath =
    /^\/api\/v\d\/(products|product|category|manufacturers|manufacturer|search|store|cart|content|config)/;
  if (
    publicPath.test(config.url || "") &&
    !(config.params && config.params.store) &&
    !/\/customer\/(login|register|password)/.test(config.url || "")
  ) {
    config.params = { store: STORE_CODE, ...(config.params || {}) };
  }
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
    // A 401 ends the session only when the call carried the token. A 401 from login or
    // register means wrong credentials, and AuthProvider shows that instead (plan module 2.1).
    const sentToken = Boolean(err?.config?.headers?.Authorization);
    if (status === 401 && sentToken && !isCredentialsCall(err?.config?.url) && typeof window !== "undefined") {
      tokenStore.clear();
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
