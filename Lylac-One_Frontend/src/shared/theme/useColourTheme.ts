"use client";
import { useEffect, useSyncExternalStore } from "react";
import { THEME_KEY, applyTheme, asThemeChoice, resolveTheme, type ThemeChoice, type ThemeId } from "./themes";

const DARK_QUERY = "(prefers-color-scheme: dark)";
const CHANGE_EVENT = "lylac:theme";

function readStored(): string | null {
  try {
    return window.localStorage.getItem(THEME_KEY);
  } catch {
    return null;
  }
}

function readChoice(): ThemeChoice {
  try {
    return asThemeChoice(JSON.parse(readStored() ?? '"light"'));
  } catch {
    return "light";
  }
}

/** The choice while storage is blocked: it lasts until the page is left. */
let unsaved: ThemeChoice | null = null;

function subscribe(onChange: () => void): () => void {
  // every picker on the page, and the other tabs of this site, show the same choice
  const onStorage = (event: StorageEvent) => {
    if (event.key === THEME_KEY || event.key === null) onChange();
  };
  window.addEventListener(CHANGE_EVENT, onChange);
  window.addEventListener("storage", onStorage);
  return () => {
    window.removeEventListener(CHANGE_EVENT, onChange);
    window.removeEventListener("storage", onStorage);
  };
}

const clientChoice = (): ThemeChoice => unsaved ?? readChoice();
// The server has no storage, so the browser's hydration render shows Light too; React renders
// again with the saved choice straight after. The first-paint script has already put that choice
// on the page, so nothing is applied until then.
const serverChoice = (): ThemeChoice => "light";
const noChange = () => () => {};

/** Saves a choice for this browser and shows it on every picker of the page. */
export function chooseTheme(choice: ThemeChoice): void {
  try {
    window.localStorage.setItem(THEME_KEY, JSON.stringify(choice));
    unsaved = null;
  } catch {
    unsaved = choice;
  }
  window.dispatchEvent(new Event(CHANGE_EVENT));
}

function deviceDark(): boolean {
  return typeof window !== "undefined" && typeof window.matchMedia === "function" && window.matchMedia(DARK_QUERY).matches;
}

/**
 * The visitor's theme choice and a way to change it. Puts the theme it shows on the page, and
 * with "system" follows the device when it switches between light and dark.
 */
export function useColourTheme(): [ThemeChoice, (choice: ThemeChoice) => void] {
  const choice = useSyncExternalStore(subscribe, clientChoice, serverChoice);
  const hydrated = useSyncExternalStore(noChange, () => true, () => false);
  useEffect(() => {
    if (!hydrated) return;
    const root = document.documentElement;
    const apply = () => applyTheme(root, resolveTheme(choice, deviceDark()));
    apply();
    if (choice !== "system" || typeof window.matchMedia !== "function") return;
    const media = window.matchMedia(DARK_QUERY);
    media.addEventListener?.("change", apply);
    return () => media.removeEventListener?.("change", apply);
  }, [choice, hydrated]);
  return [choice, chooseTheme];
}

/** The theme the page shows now, from the `data-theme` attribute; Light before any is set. */
export function readShownTheme(): ThemeId {
  if (typeof document === "undefined") return "light";
  const shown = asThemeChoice(document.documentElement.getAttribute("data-theme"));
  return shown === "system" ? "light" : shown;
}

/** Follows the theme the page shows, for pieces that colour themselves, such as a store's pages. */
export function useShownTheme(): ThemeId {
  return useSyncExternalStore(
    (onChange) => {
      const observer = new MutationObserver(onChange);
      observer.observe(document.documentElement, { attributes: true, attributeFilter: ["data-theme", "class"] });
      return () => observer.disconnect();
    },
    readShownTheme,
    () => "light",
  );
}

