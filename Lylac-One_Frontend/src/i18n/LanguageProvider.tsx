"use client";

import { createContext, useContext, useMemo, type ReactNode } from "react";
import type { Language } from "./languages";
import { createTranslate, english, type Messages, type Translate } from "./translate";

const TranslateContext = createContext<Translate>(english);

/** The root layout reads the shopper's language on the server and hands its texts to every page. */
export function LanguageProvider({ language, messages, children }: { language: Language; messages: Messages; children: ReactNode }) {
  const t = useMemo(() => createTranslate(language, messages), [language, messages]);
  return <TranslateContext.Provider value={t}>{children}</TranslateContext.Provider>;
}

/** The translate function for the shopper's language; English outside the provider. */
export const useT = (): Translate => useContext(TranslateContext);
