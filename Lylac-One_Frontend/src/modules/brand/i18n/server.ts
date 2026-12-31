import { cache } from "react";
import type { Language } from "@/i18n/languages";
import { getT, loadLanguage } from "@/i18n/server";
import { createTranslate, type Messages } from "@/i18n/translate";
import { withBrandTexts } from "./brandTexts";

const LOADERS: Record<Language, () => Promise<Messages>> = {
  en: async () => ({}),
  hi: async () => (await import("./hi.json")).default,
  gu: async () => (await import("./gu.json")).default,
  kn: async () => (await import("./kn.json")).default,
  pa: async () => (await import("./pa.json")).default,
};

/** The brand pages' texts in the visitor's language; once per request. */
export const loadBrandTexts = cache(async () => LOADERS[(await loadLanguage()).language]());

/** The translate function of the brand pages, for server components and page metadata. */
export async function getBrandT() {
  const [t, texts] = await Promise.all([getT(), loadBrandTexts()]);
  return withBrandTexts(t, createTranslate(t.language, texts), texts);
}
