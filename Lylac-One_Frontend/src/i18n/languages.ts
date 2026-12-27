// The languages a shopper can read the storefront in. Names are written in their own script.
export const LANGUAGES = [
  { code: "en", name: "English" },
  { code: "hi", name: "हिन्दी" },
  { code: "gu", name: "ગુજરાતી" },
  { code: "kn", name: "ಕನ್ನಡ" },
  { code: "pa", name: "ਪੰਜਾਬੀ" },
] as const;

export type Language = (typeof LANGUAGES)[number]["code"];

export const DEFAULT_LANGUAGE: Language = "en";

/** The cookie with the shopper's choice. A cookie, so the server sends the page in that language. */
export const LANGUAGE_COOKIE = "lylac-lang";

/** A stored value as a language; anything unknown is English. */
export function asLanguage(value: unknown): Language {
  return LANGUAGES.find((language) => language.code === value)?.code ?? DEFAULT_LANGUAGE;
}

/** The Set-Cookie text that keeps a choice for a year. */
export function languageCookie(language: Language): string {
  return `${LANGUAGE_COOKIE}=${language}; Path=/; Max-Age=31536000; SameSite=Lax`;
}
