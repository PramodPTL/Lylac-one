import { previewScreensOn } from "@/lib/previewScreens";
import { brandPath, type BrandPage } from "./brandPaths";

/** The hidden account screens that a brand page replaces (brand site plan, module 2.5). */
export const REPLACED_SCREENS: Readonly<Record<string, BrandPage>> = {
  help: "help",
  contact: "contact",
  about: "about",
  terms: "terms",
  "privacy-policy": "privacy",
};

/**
 * The page that replaces /?view=profile-sub&id=<screen>, or null when there is none yet. With the
 * preview flag on, the old screens still open, for design work.
 */
export function replacedScreenPath(params: { get(name: string): string | null }, preview = previewScreensOn()): string | null {
  if (preview || params.get("view") !== "profile-sub") return null;
  const id = params.get("id") ?? "";
  return Object.hasOwn(REPLACED_SCREENS, id) ? brandPath(REPLACED_SCREENS[id]) : null;
}
