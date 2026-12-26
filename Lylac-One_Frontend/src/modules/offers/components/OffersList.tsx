"use client";

import type { ReadablePublicOffer } from "@/types/api";
import { OfferCard } from "./OfferCard";

/** Offer cards in a grid: scrolls on phones, three across on wide screens. */
export function OffersList({ offers, currency, showTerms = false, accent, storeCode }: {
  offers: ReadablePublicOffer[];
  currency?: string | null;
  showTerms?: boolean;
  accent?: string;
  storeCode?: string;
}) {
  return (
    <div className="flex gap-4 overflow-x-auto snap-x pb-2 md:grid md:grid-cols-3 md:overflow-visible">
      {offers.map((offer) => (
        <div key={offer.code} className="snap-start min-w-[16rem] md:min-w-0">
          <OfferCard offer={offer} currency={currency} showTerms={showTerms} accent={accent} storeCode={storeCode} />
        </div>
      ))}
    </div>
  );
}
