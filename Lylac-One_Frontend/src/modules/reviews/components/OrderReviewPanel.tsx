"use client";

import { useState } from "react";
import { toast } from "sonner";
import { Card } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { useStorefrontFeatures } from "@/modules/offers/hooks/useOffers";
import type { ReadableOrderProductReview, ReadableOrderReview, ReadablePublicReview } from "@/types/api";
import { reviewProblem } from "../lib/reviewText";
import {
  deleteProductReview, deleteStoreReview, editProductReview, editStoreReview, writeProductReview, writeStoreReview,
} from "../services/reviews.service";
import { ReviewForm } from "./ReviewForm";
import { Stars } from "./Stars";
import { useT } from "@/i18n/LanguageProvider";

function Written({ review, editable, onEdit, onDelete, busy, label }: {
  review: ReadablePublicReview; editable: boolean; onEdit: () => void; onDelete: () => void; busy: boolean; label: string;
}) {
  const t = useT();
  return (
    <div className="space-y-2">
      <div className="flex flex-wrap items-center gap-2">
        {typeof review.rating === "number" && <Stars rating={review.rating} />}
        {review.edited && <span className="text-xs text-muted-foreground">{t("edited")}</span>}
      </div>
      {review.text && <p className="text-sm whitespace-pre-line break-words">{review.text}</p>}
      {review.reply && <p className="text-sm rounded-lg bg-muted p-2"><span className="font-semibold">{t("Reply:")} </span>{review.reply}</p>}
      <div className="flex flex-wrap gap-2">
        {editable && <Button type="button" variant="outline" size="sm" className="h-11" aria-label={t("Change {label}", { label })} onClick={onEdit}>{t("Change")}</Button>}
        <Button type="button" variant="ghost" size="sm" className="h-11" aria-label={t("Delete {label}", { label })} disabled={busy} onClick={onDelete}>{t("Delete")}</Button>
      </div>
    </div>
  );
}

function ProductLine({ line, orderId, storeCode, onChanged }: { line: ReadableOrderProductReview; orderId: number; storeCode: string; onChanged: () => void }) {
  const t = useT();
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const name = line.name || line.sku || t("this product");
  const review = line.review;

  async function run(action: () => Promise<unknown>, done: string) {
    setBusy(true);
    try {
      await action();
      toast.success(done);
      setOpen(false);
      onChanged();
    } catch (error) {
      toast.error(t(reviewProblem(error)));
    } finally {
      setBusy(false);
    }
  }

  return (
    <li className="border-t border-border pt-3">
      <p className="text-sm font-semibold">{name}</p>
      {review && !open ? (
        <Written
          review={review}
          editable
          busy={busy}
          label={t("review of {name}", { name })}
          onEdit={() => setOpen(true)}
          onDelete={() => review.id != null && run(() => deleteProductReview(line.productId, review.id!, storeCode), t("Review deleted"))}
        />
      ) : open || line.canReview ? (
        open ? (
          <ReviewForm
            id={`product-${line.productId}`}
            legend={t("Your rating for {name}", { name })}
            initialRating={review?.rating ?? 0}
            initialText={review?.text ?? ""}
            submitLabel={review ? t("Save review") : t("Post review")}
            busy={busy}
            onCancel={() => setOpen(false)}
            onSubmit={(rating, text) => run(
              () => review?.id != null
                ? editProductReview(line.productId, review.id, storeCode, { rating, description: text, orderId })
                : writeProductReview(line.productId, storeCode, { rating, description: text, orderId }),
              t("Thank you for your review"),
            )}
          />
        ) : (
          <Button type="button" variant="outline" size="sm" className="h-11 mt-1" aria-label={t("Review {name}", { name })} onClick={() => setOpen(true)}>
            {t("Review")}
          </Button>
        )
      ) : null}
    </li>
  );
}

/**
 * Reviews for a delivered order (storefront plan §8.9): "How was <pharmacy>?" with stars and
 * optional words, then its non-prescription products. Nothing while reviews are off.
 */
export function OrderReviewPanel({ review, orderId, storeCode, storeName, onChanged }: {
  review: ReadableOrderReview | null | undefined;
  orderId: number;
  storeCode: string;
  storeName: string;
  onChanged: () => void;
}) {
  const t = useT();
  const features = useStorefrontFeatures();
  const [editing, setEditing] = useState(false);
  const [busy, setBusy] = useState(false);
  if (!features.reviews || !review || (!review.canReview && !review.existing && review.products.length === 0)) return null;

  async function run(action: () => Promise<unknown>, done: string) {
    setBusy(true);
    try {
      await action();
      toast.success(done);
      setEditing(false);
      onChanged();
    } catch (error) {
      toast.error(t(reviewProblem(error)));
    } finally {
      setBusy(false);
    }
  }

  const existing = review.existing;
  return (
    <Card className="p-5 print:hidden">
      <h2 className="font-bold text-lg mb-3">{t("How was {storeName}?", { storeName })}</h2>
      {existing && !editing ? (
        <Written
          review={existing}
          editable={!!review.editable}
          busy={busy}
          label={t("review of {storeName}", { storeName })}
          onEdit={() => setEditing(true)}
          onDelete={() => run(() => deleteStoreReview(orderId, storeCode), t("Review deleted"))}
        />
      ) : (review.canReview || editing) ? (
        <ReviewForm
          id="store-review"
          legend={t("Your rating for {storeName}", { storeName })}
          initialRating={existing?.rating ?? 0}
          initialText={existing?.text ?? ""}
          submitLabel={existing ? t("Save review") : t("Post review")}
          busy={busy}
          onCancel={editing ? () => setEditing(false) : undefined}
          onSubmit={(rating, body) => run(
            () => existing ? editStoreReview(orderId, storeCode, { rating, body }) : writeStoreReview(orderId, storeCode, { rating, body }),
            t("Thank you for your review"),
          )}
        />
      ) : null}
      {review.products.length > 0 && (
        <div className="mt-5">
          <h3 className="font-semibold mb-2">{t("Products from this order")}</h3>
          <p className="text-xs text-muted-foreground mb-2">{t("Prescription medicines are not reviewed.")}</p>
          <ul className="space-y-3">
            {review.products.map((line) => (
              <ProductLine key={line.productId} line={line} orderId={orderId} storeCode={storeCode} onChanged={onChanged} />
            ))}
          </ul>
        </div>
      )}
    </Card>
  );
}
