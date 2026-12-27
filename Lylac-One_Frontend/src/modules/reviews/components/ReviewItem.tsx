"use client";

import { useState } from "react";
import { BadgeCheck } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import type { ReadablePublicReview } from "@/types/api";
import { MAX_REASON, monthLabel, reviewProblem } from "../lib/reviewText";
import { reportReview, type ReviewKind } from "../services/reviews.service";
import { Stars } from "./Stars";
import { useT } from "@/i18n/LanguageProvider";

/**
 * One published review: stars, words, first name, month, "Verified order", "edited" and the
 * pharmacy's reply (storefront plan §8.9). A signed-in customer can report it.
 */
export function ReviewItem({ review, kind, storeCode, storeName }: { review: ReadablePublicReview; kind: ReviewKind; storeCode: string; storeName: string }) {
  const t = useT();
  const { isAuthed } = useAuth();
  const [reporting, setReporting] = useState(false);
  const [reason, setReason] = useState("");
  const [sent, setSent] = useState(false);
  const [busy, setBusy] = useState(false);
  const formId = `report-${kind}-${review.id}`;

  async function send(event: React.FormEvent) {
    event.preventDefault();
    if (!review.id || !reason.trim()) return;
    setBusy(true);
    try {
      await reportReview(kind, review.id, storeCode, reason.trim());
      setSent(true);
      setReporting(false);
    } catch (error) {
      toast.error(t(reviewProblem(error)));
    } finally {
      setBusy(false);
    }
  }

  return (
    <li className="rounded-xl border border-border p-4">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
        {typeof review.rating === "number" && <Stars rating={review.rating} />}
        {review.verified && (
          <span className="inline-flex items-center gap-1 text-xs font-medium text-emerald-800 dark:text-emerald-300">
            <BadgeCheck className="w-3.5 h-3.5" aria-hidden /> {" "}{t("Verified order")}
          </span>
        )}
      </div>
      {review.text && <p className="text-sm mt-2 whitespace-pre-line break-words">{review.text}</p>}
      <p className="text-xs text-muted-foreground mt-2">
        {[review.firstName || t("A customer"), monthLabel(review.month, t), review.edited ? t("edited") : ""].filter(Boolean).join(" · ")}
      </p>
      {review.reply && (
        <div className="mt-3 rounded-lg bg-muted p-3">
          <p className="text-xs font-semibold">{t("Reply from {storeName}", { storeName })}</p>
          <p className="text-sm mt-1 whitespace-pre-line break-words">{review.reply}</p>
        </div>
      )}
      {isAuthed && review.id != null && (
        <div className="mt-2">
          {sent ? (
            <p className="text-xs text-muted-foreground" role="status">{t("Thank you. Lylac-One will look at this review.")}</p>
          ) : reporting ? (
            <form onSubmit={send} className="mt-2 space-y-2">
              <label htmlFor={formId} className="text-sm font-medium">{t("Why are you reporting this review?")}</label>
              <input
                id={formId}
                value={reason}
                maxLength={MAX_REASON}
                onChange={(e) => setReason(e.target.value)}
                className="w-full rounded-md border border-border bg-background px-3 h-11 text-sm"
              />
              <div className="flex gap-2">
                <Button type="submit" size="sm" className="h-11" disabled={busy || !reason.trim()}>{t("Send report")}</Button>
                <Button type="button" size="sm" variant="ghost" className="h-11" onClick={() => setReporting(false)}>{t("Cancel")}</Button>
              </div>
            </form>
          ) : (
            <button type="button" aria-label={t("Report this review")} className="text-xs text-muted-foreground underline underline-offset-2 min-h-11" onClick={() => setReporting(true)}>
              {t("Report")}
            </button>
          )}
        </div>
      )}
    </li>
  );
}
