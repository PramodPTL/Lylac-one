import type { Messages, Translate } from "@/i18n/translate";

// The texts of Lylac-One's own pages (brand site plan, module 6.7). They are long, so they have
// language files of their own beside this file, and the shopping pages never load them. Pages use
// b("Text"); constants are marked with brandMsg(). brandTexts.test.ts checks that every text is there.

/** Marks a brand page text that is kept in a constant, so the test finds it. */
export const brandMsg = (text: string): string => text;

/** t(), but looking in the brand pages' own texts first. */
export function withBrandTexts(t: Translate, own: Translate, texts: Messages): Translate {
  const pick = (text: string) => (Object.hasOwn(texts, text) ? own : t);
  const b = (text: string, values?: Parameters<Translate>[1]) => pick(text)(text, values);
  return Object.assign(b, { rich: ((text, values) => pick(text).rich(text, values)) as Translate["rich"], locale: t.locale, language: t.language });
}
