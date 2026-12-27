'use client';
// The one place that owns the customer session (plan module 2.1): token state, profile,
// sign-in, sign-up, sign-out, silent refresh and the reaction to an expired session.
// Components read it with useAuth(); nothing else listens for lylac:unauthorized.

import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, useSyncExternalStore, type ReactNode } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { authApi } from '@/services';
import { sessionStore, type ApiError } from '@/lib/api';
import type { AuthenticationResponse, PersistableCustomer, ReadableCustomer } from '@/types/api';
import type { LoginRequest } from './services/auth.service';
import { accountSyncMessage, clearSessionData, refreshDelayAt, signInErrorMessage } from './session';
import { cart } from '@/modules/cart/hooks/useCart';
import { useT } from "@/i18n/LanguageProvider";

export interface AuthState {
  /** Changes with each session: the token, or a cookie session's CSRF token (ADR 0024). Null when signed out. */
  token: string | null;
  isAuthed: boolean;
  profile: ReadableCustomer | undefined;
  profileLoading: boolean;
  login: (request: LoginRequest) => Promise<AuthenticationResponse>;
  loggingIn: boolean;
  register: (customer: PersistableCustomer) => Promise<AuthenticationResponse>;
  registering: boolean;
  /** Clears the token and every cached customer item, then reloads in the signed-out state. */
  logout: () => void;
}

const AuthContext = createContext<AuthState | null>(null);

/**
 * The stored session (the token, or the cookie session's CSRF token, ADR 0024), or null (and
 * cleared) when it has already ended.
 */
function liveToken(): string | null {
  const session = sessionStore.current();
  if (session && refreshDelayAt(sessionStore.expires(), Date.now()) === null) {
    sessionStore.clear();
    return null;
  }
  return session;
}

/** No subscription: the value below only changes once, from the server's answer to the browser's. */
const noChange = () => () => {};

/** Leaves no customer data behind and reloads, so every screen starts signed out. */
function endSession() {
  if (typeof window === 'undefined') return;
  clearSessionData(window.localStorage);
  // A full reload on purpose: in-memory cart, wishlist and recent items would otherwise
  // be written back to localStorage by usePersistedState after we cleared them.
  // eslint-disable-next-line @next/next/no-location-assign-relative-destination
  window.location.assign('/');
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const t = useT();
  const qc = useQueryClient();
  const [storedToken, setToken] = useState<string | null>(liveToken);
  // The server has no token, so the browser's first render must not show one either, or a
  // signed-in page fails to hydrate (React error 418: the Login button against the Account
  // button in the header). React renders again with the stored token straight after.
  const hydrated = useSyncExternalStore(noChange, () => true, () => false);
  const token = hydrated ? storedToken : null;

  // Another tab signed in or out.
  useEffect(() => {
    const onStorage = (e: StorageEvent) => {
      if (e.key === null || e.key === sessionStore.storageKey()) setToken(liveToken());
    };
    window.addEventListener('storage', onStorage);
    return () => window.removeEventListener('storage', onStorage);
  }, []);

  // Carts follow the account (ADR 0042). When a session starts (here or in another tab), this
  // device's carts are claimed for it and the account's other carts are shown; when another tab
  // signs out, the carts held in memory are dropped so their codes are not written back.
  const syncedFor = useRef<string | null>(null);
  useEffect(() => {
    if (!token) {
      if (syncedFor.current) cart.reset();
      syncedFor.current = null;
      return;
    }
    if (syncedFor.current === token) return;
    syncedFor.current = token;
    cart
      .syncAccount()
      .then((result) => {
        const message = accountSyncMessage(result);
        if (message) toast.message(t(message));
      })
      .catch(() => undefined); // the cart shows its own error
  }, [token, t]);

  // The API answered 401 to a call that carried the token (see lib/api.ts).
  useEffect(() => {
    const onUnauthorized = () => {
      toast.error(t("Your session has ended. Please sign in again."));
      setToken(null);
      qc.clear();
      clearSessionData(window.localStorage);
      cart.reset();
    };
    window.addEventListener('lylac:unauthorized', onUnauthorized);
    return () => window.removeEventListener('lylac:unauthorized', onUnauthorized);
  }, [qc, t]);

  // Silent refresh: once less than a day is left, swap the token for a new one.
  useEffect(() => {
    if (!token) return;
    // liveToken() already dropped an ended session, so null here only means "no end time".
    const delay = refreshDelayAt(sessionStore.expires(), Date.now());
    if (delay === null) return;
    const timer = window.setTimeout(() => {
      authApi
        .refreshToken()
        .then(() => setToken(sessionStore.current()))
        .catch(() => undefined); // a 401 here ends the session through lylac:unauthorized
    }, delay);
    return () => window.clearTimeout(timer);
  }, [token]);

  const profile = useQuery({
    queryKey: ['profile'],
    queryFn: authApi.getProfile,
    enabled: !!token,
    retry: 0,
  });

  const loginMut = useMutation<AuthenticationResponse, ApiError, LoginRequest>({
    mutationFn: authApi.login,
    onSuccess: () => {
      // One account works at every store (ADR 0017); /auth calls follow the store being viewed.
      setToken(sessionStore.current());
      qc.invalidateQueries({ queryKey: ['profile'] });
      toast.success(t("Welcome back!"));
    },
    onError: (e) => toast.error(t(signInErrorMessage(e))),
  });

  const registerMut = useMutation<AuthenticationResponse, ApiError, PersistableCustomer>({
    mutationFn: authApi.register,
    onSuccess: () => {
      setToken(sessionStore.current());
      qc.invalidateQueries({ queryKey: ['profile'] });
      toast.success(t("Welcome to Lylac One!"));
    },
  });

  const logout = useCallback(() => {
    // Wait for the API to remove a session cookie before the page reloads.
    void authApi.logout().finally(() => {
      setToken(null);
      qc.clear();
      endSession();
    });
  }, [qc]);

  const value = useMemo<AuthState>(
    () => ({
      token,
      isAuthed: !!token,
      profile: profile.data,
      profileLoading: profile.isLoading,
      login: loginMut.mutateAsync,
      loggingIn: loginMut.isPending,
      register: registerMut.mutateAsync,
      registering: registerMut.isPending,
      logout,
    }),
    [token, profile.data, profile.isLoading, loginMut.mutateAsync, loginMut.isPending,
      registerMut.mutateAsync, registerMut.isPending, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider (see providers/Providers.tsx)');
  return ctx;
}
