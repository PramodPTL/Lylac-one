'use client';
// The one place that owns the customer session (plan module 2.1): token state, profile,
// sign-in, sign-up, sign-out, silent refresh and the reaction to an expired session.
// Components read it with useAuth(); nothing else listens for lylac:unauthorized.

import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { authApi } from '@/services';
import { STORE_CODE, tokenStore, type ApiError } from '@/lib/api';
import { accountStore, storeForNewSession } from '@/lib/storeContext';
import type { AuthenticationResponse, PersistableCustomer, ReadableCustomer } from '@/types/api';
import type { LoginRequest } from './services/auth.service';
import { clearSessionData, refreshDelay, signInErrorMessage } from './session';

export interface AuthState {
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

/** The stored token, or null (and cleared) when it has already expired. */
function liveToken(): string | null {
  const token = tokenStore.get();
  if (token && refreshDelay(token, Date.now()) === null) {
    tokenStore.clear();
    return null;
  }
  // A session from before plan module 2.4 signed in without a store, so the backend used DEFAULT.
  if (token && !accountStore.get()) accountStore.set('DEFAULT');
  return token;
}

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
  const qc = useQueryClient();
  const [token, setToken] = useState<string | null>(liveToken);

  // Another tab signed in or out.
  useEffect(() => {
    const onStorage = (e: StorageEvent) => {
      if (e.key === null || e.key === 'lylac-token') setToken(liveToken());
    };
    window.addEventListener('storage', onStorage);
    return () => window.removeEventListener('storage', onStorage);
  }, []);

  // The API answered 401 to a call that carried the token (see lib/api.ts).
  useEffect(() => {
    const onUnauthorized = () => {
      toast.error('Your session has ended. Please sign in again.');
      setToken(null);
      qc.clear();
      clearSessionData(window.localStorage);
    };
    window.addEventListener('lylac:unauthorized', onUnauthorized);
    return () => window.removeEventListener('lylac:unauthorized', onUnauthorized);
  }, [qc]);

  // Silent refresh: once less than a day is left, swap the token for a new one.
  useEffect(() => {
    if (!token) return;
    // liveToken() already dropped an expired token, so null here only means "not a JWT".
    const delay = refreshDelay(token, Date.now());
    if (delay === null) return;
    const timer = window.setTimeout(() => {
      authApi
        .refreshToken()
        .then(() => setToken(tokenStore.get()))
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
      // The account belongs to the store it signed in to; later /auth calls go there.
      accountStore.set(storeForNewSession(STORE_CODE));
      setToken(tokenStore.get());
      qc.invalidateQueries({ queryKey: ['profile'] });
      toast.success('Welcome back!');
    },
    onError: (e) => toast.error(signInErrorMessage(e)),
  });

  const registerMut = useMutation<AuthenticationResponse, ApiError, PersistableCustomer>({
    mutationFn: authApi.register,
    onSuccess: (_data, customer) => {
      accountStore.set(customer.storeCode ?? storeForNewSession(STORE_CODE));
      setToken(tokenStore.get());
      qc.invalidateQueries({ queryKey: ['profile'] });
      toast.success('Welcome to Lylac One!');
    },
  });

  const logout = useCallback(() => {
    authApi.logout();
    setToken(null);
    qc.clear();
    endSession();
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
