"use client";

import { Heart } from "lucide-react";
import { useT } from "@/i18n/LanguageProvider";

/** Saves a pharmacy for the shopper, or takes it off the list. */
export function SaveStoreButton({ name, saved, onToggle }: { name: string; saved: boolean; onToggle: () => void }) {
  const t = useT();
  return (
    <button
      type="button"
      onClick={onToggle}
      aria-pressed={saved}
      className="inline-flex min-h-11 items-center gap-2 rounded-full border px-4 text-sm font-semibold hover:bg-muted"
    >
      <Heart aria-hidden className={`h-4 w-4 ${saved ? "fill-current text-rose-600" : ""}`} />
      <span>{t(saved ? "Saved pharmacy" : "Save pharmacy")}<span className="sr-only">: {name}</span></span>
    </button>
  );
}
