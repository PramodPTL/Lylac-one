"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import type { ReadableStoreReviewList } from "@/types/api";
import { starShare, summaryLine } from "../lib/reviewText";
import { useStoreReviews } from "../hooks/useReviews";
import { ReviewItem } from "./ReviewItem";
import { Stars } from "./Stars";
import { useT } from "@/i18n/LanguageProvider";

/** The rating and spread by star; the average only from 3 reviews (storefront plan §8.9). */
export function ReviewSummary({ data }: { data: ReadableStoreReviewList }) {
  const t = useT();
  const { summary } = data;
  return (
    <div className="flex flex-col sm:flex-row gap-4 sm:items-center">
      <div>
        {typeof summary.average === "number" && <Stars rating={summary.average} size="w-5 h-5" />}
        <p className="text-sm font-semibold mt-1">{summaryLine(summary, t)}</p>
        <p className="text-xs text-muted-foreground">{t("Every review comes from a delivered order.")}</p>
      </div>
      {summary.count > 0 && (
        <ul className="flex-1 space-y-1 max-w-xs" aria-label={t("Reviews by stars")}>
          {[5, 4, 3, 2, 1].map((star) => (
            <li key={star} className="flex items-center gap-2 text-xs">
              <span className="w-12 shrink-0">{t(star === 1 ? "{star} star" : "{star} stars", { star })}</span>
              <span className="h-2 flex-1 rounded-full bg-muted overflow-hidden" aria-hidden>
                <span className="block h-full bg-amber-500" style={{ width: `${starShare(summary, star)}%` }} />
              </span>
              <span className="w-6 text-right">{summary.stars?.[star - 1] ?? 0}</span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

/** The pharmacy's reviews for its information page; nothing while reviews are off. */
export function StoreReviewsBlock({ storeCode, storeName, headingId = "store-reviews" }: { storeCode: string; storeName: string; headingId?: string }) {
  const t = useT();
  const [count, setCount] = useState(10);
  const { enabled, data } = useStoreReviews(storeCode, count);
  if (!enabled || !data) return null;
  return (
    <section className="mt-8" aria-labelledby={headingId}>
      <h2 id={headingId} className="text-xl font-bold mb-3">{t("Reviews of {storeName}", { storeName })}</h2>
      <ReviewSummary data={data} />
      {data.reviews.length > 0 && (
        <ul className="mt-4 space-y-3">
          {data.reviews.map((review) => (
            <ReviewItem key={review.id} review={review} kind="store" storeCode={storeCode} storeName={storeName} />
          ))}
        </ul>
      )}
      {data.recordsTotal > data.reviews.length && (
        <Button variant="outline" className="mt-4 h-11 rounded-full" onClick={() => setCount((c) => c + 10)}>
          {t("Show more reviews")}
        </Button>
      )}
    </section>
  );
}
