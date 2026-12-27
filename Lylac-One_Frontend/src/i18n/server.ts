import { cache } from "react";
import { cookies } from "next/headers";
import { asLanguage, LANGUAGE_COOKIE, type Language } from "./languages";
import { createTranslate, type Messages } from "./translate";

const LOADERS: Record<Language, () => Promise<Messages>> = {
  en: async () => ({}),
  hi: async () => (await import("./messages/hi.json")).default,
  gu: async () => (await import("./messages/gu.json")).default,
  kn: async () => (await import("./messages/kn.json")).default,
  pa: async () => (await import("./messages/pa.json")).default,
};

/** The shopper's language and its texts, from the cookie; once per request. */
export const loadLanguage = cache(async () => {
  const language = asLanguage((await cookies()).get(LANGUAGE_COOKIE)?.value);
  return { language, messages: await LOADERS[language]() };
});

/** The translate function for server components and page metadata. */
export async function getT() {
  const { language, messages } = await loadLanguage();
  return createTranslate(language, messages);
}
