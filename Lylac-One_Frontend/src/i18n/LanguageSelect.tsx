"use client";

import { Globe } from "lucide-react";
import { useRouter } from "next/navigation";
import { languageCookie, LANGUAGES, asLanguage } from "./languages";
import { useT } from "./LanguageProvider";

/** Keeps the choice and shows the page in it; the cart and forms stay as they are. */
export function useChooseLanguage() {
  const router = useRouter();
  return (value: string) => {
    document.cookie = languageCookie(asLanguage(value));
    router.refresh();
  };
}

/** The language choice. `compact` shows only the globe, with the device's own list on top of it. */
export function LanguageSelect({ compact = false, className = "" }: { compact?: boolean; className?: string }) {
  const t = useT();
  const choose = useChooseLanguage();
  return (
    <label
      className={`relative inline-flex items-center gap-2 focus-within:outline-2 focus-within:outline-ring ${
        compact ? "p-2.5 rounded-full hover:bg-muted" : ""
      } ${className}`}
    >
      <Globe className={compact ? "w-5 h-5" : "w-4 h-4"} aria-hidden />
      <select
        aria-label={t("Language")}
        value={t.language}
        onChange={(event) => choose(event.target.value)}
        className={compact ? "absolute inset-0 w-full cursor-pointer opacity-0" : "min-h-11 flex-1 cursor-pointer bg-transparent outline-none"}
      >
        {LANGUAGES.map((language) => (
          <option key={language.code} value={language.code} lang={language.code} className="bg-background text-foreground">
            {language.name}
          </option>
        ))}
      </select>
    </label>
  );
}
