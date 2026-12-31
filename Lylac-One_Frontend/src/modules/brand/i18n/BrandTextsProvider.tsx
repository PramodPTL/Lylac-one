"use client";

import { createContext, useContext, useMemo, type ReactNode } from "react";
import { useT } from "@/i18n/LanguageProvider";
import { createTranslate, type Messages } from "@/i18n/translate";
import { withBrandTexts } from "./brandTexts";

const TextsContext = createContext<Messages>({});

/** The brand layout hands its pages' texts to the forms and the search on them. */
export function BrandTextsProvider({ texts, children }: { texts: Messages; children: ReactNode }) {
  return <TextsContext.Provider value={texts}>{children}</TextsContext.Provider>;
}

/** The translate function of the brand pages, for client components. */
export function useBrandT() {
  const t = useT();
  const texts = useContext(TextsContext);
  return useMemo(() => withBrandTexts(t, createTranslate(t.language, texts), texts), [t, texts]);
}
