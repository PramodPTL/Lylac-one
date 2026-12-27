"use client";

import { Star } from "lucide-react";
import { useT } from "@/i18n/LanguageProvider";

/** Choosing 1 to 5 stars: a group of radio buttons, so it works with a keyboard and a screen reader. */
export function StarInput({ name, value, onChange, legend }: { name: string; value: number; onChange: (value: number) => void; legend: string }) {
  const t = useT();
  return (
    <fieldset>
      <legend className="text-sm font-medium mb-1">{legend}</legend>
      <div className="flex gap-1">
        {[1, 2, 3, 4, 5].map((star) => (
          <label key={star} className="inline-flex h-11 w-11 items-center justify-center rounded-full cursor-pointer has-[:focus-visible]:ring-2 has-[:focus-visible]:ring-ring">
            <input
              type="radio"
              name={name}
              value={star}
              checked={value === star}
              onChange={() => onChange(star)}
              className="sr-only"
            />
            <Star className={`w-6 h-6 ${star <= value ? "fill-current text-amber-600 dark:text-amber-400" : "text-muted-foreground"}`} aria-hidden />
            <span className="sr-only">{star === 1 ? "1 star" : t("{star} stars", { star })}</span>
          </label>
        ))}
      </div>
    </fieldset>
  );
}
