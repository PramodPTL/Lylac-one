"use client";

import Link from "next/link";
import { storePaths } from "@/lib/storeSlug";
import type { HomeContext } from "@/modules/store/sections/context";
import type { PlacedSection } from "@/modules/store/sections/layout";
import { useStoreReviews } from "../hooks/useReviews";
import { ReviewItem } from "./ReviewItem";
import { ReviewSummary } from "./StoreReviewsBlock";
import { useT } from "@/i18n/LanguageProvider";

/** The REVIEWS home section (storefront plan §7, R4): hidden under 3 published reviews or while off. */
export function ReviewsSection({ ctx, section }: { ctx: HomeContext; section: PlacedSection }) {
  const t = useT();
  const limit = Math.min(10, Math.max(3, Number(section.settings.limit) || 5));
  const { data } = useStoreReviews(ctx.store.code, limit);
  if (!data || data.summary.count < 3) return null;
  const id = `reviews-${section.key}`;
  return (
    <section id="reviews" className="container mt-10" aria-labelledby={id}>
      <div className="flex items-end justify-between gap-4 mb-4">
        <h2 id={id} className="text-xl md:text-2xl font-extrabold tracking-tight">{section.record?.title || t("What customers say")}</h2>
        <Link href={`${storePaths.about(ctx.store.slug)}#store-reviews`} className="text-sm font-semibold hover:underline" style={{ color: ctx.theme.primary }}>
          {t("All reviews")}
        </Link>
      </div>
      <ReviewSummary data={data} />
      <ul className="mt-4 grid gap-3 md:grid-cols-3">
        {data.reviews.slice(0, limit).map((review) => (
          <ReviewItem key={review.id} review={review} kind="store" storeCode={ctx.store.code} storeName={ctx.store.name} />
        ))}
      </ul>
    </section>
  );
}
