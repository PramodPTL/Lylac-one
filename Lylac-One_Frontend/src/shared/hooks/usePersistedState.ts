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

export type ColourTheme = 'light' | 'dark' | 'system';

const DARK_QUERY = '(prefers-color-scheme: dark)';

/** Whether a theme choice shows dark colours; "system" follows the device setting. */
export function showsDark(theme: ColourTheme, deviceDark: boolean): boolean {
  return theme === 'dark' || (theme === 'system' && deviceDark);
}

/** A stored value as a theme choice: anything unknown (an old or hand-edited value) is light. */
export function asColourTheme(value: unknown): ColourTheme {
  return value === 'dark' || value === 'system' ? value : 'light';
}

export function useDarkMode(): [ColourTheme, Dispatch<SetStateAction<ColourTheme>>] {
  const [stored, setTheme] = usePersistedState<ColourTheme>('lylac-theme', 'light');
  const theme = asColourTheme(stored);
  useEffect(() => {
    if (typeof document === 'undefined') return;
    const root = document.documentElement;
    const media = typeof window !== 'undefined' && window.matchMedia ? window.matchMedia(DARK_QUERY) : null;
    const apply = () => root.classList.toggle('dark', showsDark(theme, media?.matches ?? false));
    apply();
    // "System" follows the device when it switches between light and dark.
    if (theme !== 'system' || !media) return;
    media.addEventListener('change', apply);
    return () => media.removeEventListener('change', apply);
  }, [theme]);
  return [theme, setTheme];
}
