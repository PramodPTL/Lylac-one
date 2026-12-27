"use client";

import { useState } from "react";
import { Check, Copy, Tag } from "lucide-react";
import type { ReadablePublicOffer } from "@/types/api";
import { NOT_ON_PRESCRIPTION, offerConditions, offerEnds, offerValue } from "../lib/offerText";
import { track } from "@/modules/analytics/lib/events";
import { useT } from "@/i18n/LanguageProvider";

/**
 * One offer code (storefront plan §8.8): title, what you get, the code with Copy, the minimum order,
 * the maximum discount, the end date and "Not valid on prescription medicines". The cart passes
 * onApply to put the code straight on the cart; full terms show on the offers page.
 */
export function OfferCard({
  offer,
  currency,
  showTerms = false,
  onApply,
  applying = false,
  accent,
  storeCode,
}: {
  offer: ReadablePublicOffer;
  currency?: string | null;
  showTerms?: boolean;
  onApply?: (code: string) => void;
  applying?: boolean;
  accent?: string;
  /** The pharmacy, for counting a copied code while analytics are on (R6). */
  storeCode?: string;
}) {
  const t = useT();
  const [copied, setCopied] = useState(false);
  const copy = async () => {
    try {
      await navigator.clipboard?.writeText(offer.code);
      setCopied(true);
      track(storeCode, "OFFER_COPIED", offer.code);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      setCopied(false);
    }
  };
  const ends = offerEnds(offer.endsAt, t);
  return (
    <article className="rounded-2xl border bg-card p-4 flex flex-col gap-2" aria-label={t("Offer {code}", { code: offer.code })}>
      <p className="flex items-center gap-2 text-sm font-semibold" style={accent ? { color: accent } : undefined}>
        <Tag className="w-4 h-4" aria-hidden /> {offerValue(offer, currency, t)}
      </p>
      <h3 className="font-bold leading-snug">{offer.title}</h3>
      <ul className="text-sm text-muted-foreground space-y-0.5">
        {offerConditions(offer, currency, t).map((line) => (
          <li key={line}>{line}</li>
        ))}
        {ends && <li>{ends}</li>}
        <li>{t(NOT_ON_PRESCRIPTION)}</li>
      </ul>
      {showTerms && offer.terms && <p className="text-sm whitespace-pre-line border-t pt-2">{offer.terms}</p>}
      <div className="mt-auto flex flex-wrap items-center gap-2 pt-1">
        <span className="rounded-lg border border-dashed px-2.5 py-1 font-mono font-bold tracking-wide">{offer.code}</span>
        <button
          type="button"
          onClick={copy}
          className="inline-flex h-11 items-center gap-1.5 rounded-lg px-3 text-sm font-semibold border"
          aria-label={t("Copy code {code}", { code: offer.code })}
        >
          {copied ? <Check className="w-4 h-4" aria-hidden /> : <Copy className="w-4 h-4" aria-hidden />}
          {t(copied ? "Copied" : "Copy")}
        </button>
        {onApply && (
          <button
            type="button"
            onClick={() => onApply(offer.code)}
            disabled={applying}
            className="inline-flex h-11 items-center rounded-lg px-3 text-sm font-semibold text-white disabled:opacity-60"
            style={{ background: accent || "hsl(var(--primary))" }}
            aria-label={t("Apply code {code}", { code: offer.code })}
          >
            {t("Apply")}
          </button>
        )}
      </div>
      <span className="sr-only" aria-live="polite">{copied ? t("Code {code} copied", { code: offer.code }) : ""}</span>
    </article>
  );
}
