import { createElement, Fragment, type ReactNode } from "react";
import { DEFAULT_LANGUAGE, type Language } from "./languages";

// The English text is the key: t("Add to cart"). A text without a translation shows in English.
// {name} in a text is replaced by the value of that name.

export type Messages = Readonly<Record<string, string>>;
type Values = Record<string, string | number | null | undefined>;

export interface Translate {
  (text: string, values?: Values): string;
  /** Like t(), for texts with an element inside, such as a name in bold. */
  rich: (text: string, values: Record<string, ReactNode>) => ReactNode[];
  /** The locale for dates in this language, with the digits 0 to 9. */
  locale: string;
  language: Language;
}

export function createTranslate(language: Language, messages: Messages): Translate {
  const lookUp = (text: string) => (Object.hasOwn(messages, text) && messages[text]) || text;
  const t = (text: string, values?: Values) =>
    values
      ? lookUp(text).replace(/\{(\w+)\}/g, (whole, name: string) => (name in values ? String(values[name] ?? "") : whole))
      : lookUp(text);
  return Object.assign(t, {
    // split() with a group gives text and names in turn
    rich: (text: string, values: Record<string, ReactNode>) =>
      lookUp(text).split(/\{(\w+)\}/).map((part, index) => (index % 2 ? createElement(Fragment, { key: index }, values[part]) : part)),
    locale: `${language}-IN-u-nu-latn`,
    language,
  });
}

/** Texts as they are written in the code. */
export const english: Translate = createTranslate(DEFAULT_LANGUAGE, {});

/** Marks a text that is kept in a constant and translated where it is shown, so the tests find it. */
export const msg = (text: string): string => text;
