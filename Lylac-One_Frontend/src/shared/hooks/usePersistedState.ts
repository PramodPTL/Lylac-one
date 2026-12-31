'use client';
import { useEffect, useState, useSyncExternalStore, type Dispatch, type SetStateAction } from 'react';

/** No subscription: the value only changes once, from the server's answer to the browser's. */
const noChange = () => () => {};

export function usePersistedState<T>(key: string, initial: T): [T, Dispatch<SetStateAction<T>>] {
  const [state, setState] = useState<T>(() => {
    if (typeof window === 'undefined') return initial;
    try {
      const raw = window.localStorage.getItem(key);
      return raw ? (JSON.parse(raw) as T) : initial;
    } catch { return initial; }
  });
  useEffect(() => {
    try { window.localStorage.setItem(key, JSON.stringify(state)); } catch {}
  }, [key, state]);
  // The server has no storage, so the browser's hydration render shows `initial` too; React
  // renders again with the stored value straight after. Otherwise the page fails to hydrate.
  const hydrated = useSyncExternalStore(noChange, () => true, () => false);
  return [hydrated ? state : initial, setState];
}
