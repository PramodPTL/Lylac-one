"use client";
import { useEffect, useState } from "react";

export type DocumentTheme = "light" | "dark";

/** The theme the page shows now: dark when the root element has the `dark` class. */
export function readDocumentTheme(): DocumentTheme {
  if (typeof document === "undefined") return "light";
  return document.documentElement.classList.contains("dark") ? "dark" : "light";
}

/**
 * Follows the `dark` class that useColourTheme puts (dark themes only) on the root element, so pieces rendered
 * outside the page (such as toasts) match the theme the visitor picked (plan module 7.4).
 */
export function useDocumentTheme(): DocumentTheme {
  const [theme, setTheme] = useState<DocumentTheme>("light");
  useEffect(() => {
    const update = () => setTheme(readDocumentTheme());
    update();
    const observer = new MutationObserver(update);
    observer.observe(document.documentElement, { attributes: true, attributeFilter: ["class"] });
    return () => observer.disconnect();
  }, []);
  return theme;
}
