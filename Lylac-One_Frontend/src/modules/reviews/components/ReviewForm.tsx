"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { MAX_TEXT, draftProblem } from "../lib/reviewText";
import { StarInput } from "./StarInput";
import { useT } from "@/i18n/LanguageProvider";

/** Stars and optional words, for a new review or a change to one. */
export function ReviewForm({ id, legend, initialRating = 0, initialText = "", submitLabel, busy, onSubmit, onCancel }: {
  id: string;
  legend: string;
  initialRating?: number;
  initialText?: string;
  submitLabel: string;
  busy: boolean;
  onSubmit: (rating: number, text: string) => void;
  onCancel?: () => void;
}) {
  const t = useT();
  const [rating, setRating] = useState(initialRating);
  const [text, setText] = useState(initialText);
  const [problem, setProblem] = useState<string | null>(null);

  function submit(event: React.FormEvent) {
    event.preventDefault();
    const found = draftProblem(rating, text);
    setProblem(found);
    if (!found) onSubmit(rating, text.trim());
  }

  return (
    <form onSubmit={submit} className="space-y-3" noValidate>
      <StarInput name={`${id}-stars`} value={rating} onChange={setRating} legend={legend} />
      <div>
        <label htmlFor={`${id}-text`} className="text-sm font-medium">{t("Your words (optional)")}</label>
        <textarea
          id={`${id}-text`}
          value={text}
          maxLength={MAX_TEXT}
          rows={3}
          onChange={(e) => setText(e.target.value)}
          aria-describedby={`${id}-hint`}
          className="mt-1 w-full rounded-md border border-border bg-background p-3 text-sm"
        />
        <p id={`${id}-hint`} className="text-xs text-muted-foreground">
          {t("Shown with your first name. Please leave out web addresses, e-mail addresses and phone numbers.")}
        </p>
      </div>
      {problem && <p className="text-sm text-destructive" role="alert">{t(problem)}</p>}
      <div className="flex flex-wrap gap-2">
        <Button type="submit" className="h-11 rounded-full" disabled={busy}>{submitLabel}</Button>
        {onCancel && <Button type="button" variant="ghost" className="h-11" onClick={onCancel}>{t("Cancel")}</Button>}
      </div>
    </form>
  );
}
