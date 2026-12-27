"use client";

import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { orderApi } from "@/services";
import { CANCEL_NOTE_MAX, CANCEL_REASONS, type CancelReason } from "../services/order.service";
import { orderErrorMessage } from "../lib/orderErrors";
import { useT } from "@/i18n/LanguageProvider";

// Cancel order (customer frontend Phase 4, 4.3): offered only while the order is placed and not yet
// being prepared (D6). The customer may give a reason from a short list (D8); the pharmacy is told
// by email. The request is never retried, and a 409 means the pharmacy has already moved the order on.
export function CancelOrderButton({
  allowed,
  orderId,
  storeCode,
  storeName,
  storePhone,
  onChanged,
}: {
  /** The order can be cancelled now; the refusal message stays even after it no longer can. */
  allowed: boolean;
  orderId: number | string;
  storeCode: string;
  storeName: string;
  storePhone?: string;
  /** Reloads the order after a cancel or a refusal. */
  onChanged: () => void;
}) {
  const t = useT();
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState<CancelReason | "">("");
  const [note, setNote] = useState("");
  const [refused, setRefused] = useState("");

  const cancel = useMutation({
    mutationFn: () => orderApi.cancelOrder(orderId, storeCode, reason || null, note),
    retry: false,
    onSuccess: () => {
      setOpen(false);
      toast.success(t("Your order is cancelled"));
      queryClient.invalidateQueries({ queryKey: ["orders"] });
      onChanged();
    },
    onError: (error) => {
      const status = (error as { status?: number } | null)?.status;
      if (status === 409) {
        // The sheet closes and the reason stays on the page, since the reloaded order no longer offers a cancel.
        setOpen(false);
        setRefused(t("{storeName} has already started this order, so it can no longer be cancelled here. Please contact them.", { storeName: storeName || t("The pharmacy") }));
        onChanged();
      } else {
        setRefused(t(orderErrorMessage(error, t("We couldn't cancel this order. Please try again."))));
      }
    },
  });

  return (
    <>
      {allowed && (
        <Button
          type="button"
          variant="outline"
          className="w-full rounded-full text-destructive border-destructive/40"
          onClick={() => {
            setRefused("");
            setOpen(true);
          }}
        >
          {t("Cancel order")}
        </Button>
      )}
      {refused && !open && (
        <div role="alert" className="text-sm text-destructive">
          <p>{refused}</p>
          {storePhone && (
            <a className="font-semibold underline" href={`tel:${storePhone.replace(/[^\d+]/g, "")}`}>
              {t("Call {storePhone}", { storePhone })}
            </a>
          )}
        </div>
      )}
      <Sheet open={open} onOpenChange={(next) => !cancel.isPending && setOpen(next)}>
        <SheetContent side="bottom" className="max-h-[85vh] overflow-y-auto">
          <SheetHeader>
            <SheetTitle>{t("Cancel this order?")}</SheetTitle>
            <SheetDescription>
              {t("{storeName} will not prepare it, and this cannot be undone.", { storeName: storeName || t("The pharmacy") })}
            </SheetDescription>
          </SheetHeader>
          <fieldset className="mt-4 space-y-2 text-sm">
            <legend className="font-semibold mb-1">{t("Why are you cancelling? (optional)")}</legend>
            {CANCEL_REASONS.map((option) => (
              <label key={option.code} className="flex items-center gap-2">
                <input
                  type="radio"
                  name="cancel-reason"
                  value={option.code}
                  checked={reason === option.code}
                  onChange={() => setReason(option.code)}
                />
                {t(option.label)}
              </label>
            ))}
          </fieldset>
          {reason === "OTHER" && (
            <label className="block mt-3 text-sm">
              <span className="font-semibold">{t("Tell the pharmacy more (optional)")}</span>
              <textarea
                className="mt-1 w-full rounded-md border bg-background p-2"
                rows={3}
                maxLength={CANCEL_NOTE_MAX}
                value={note}
                onChange={(event) => setNote(event.target.value)}
              />
              <span className="text-xs text-muted-foreground">
                {t("{count} of {CANCEL_NOTE_MAX} characters", { count: note.length, CANCEL_NOTE_MAX })}
              </span>
            </label>
          )}
          {refused && open && (
            <div role="alert" className="mt-3 text-sm text-destructive">
              <p>{refused}</p>
              {storePhone && (
                <a className="font-semibold underline" href={`tel:${storePhone.replace(/[^\d+]/g, "")}`}>
                  {t("Call {storePhone}", { storePhone })}
                </a>
              )}
            </div>
          )}
          <div className="mt-4 flex flex-col gap-2">
            <Button
              type="button"
              variant="destructive"
              className="rounded-full"
              disabled={cancel.isPending}
              onClick={() => {
                setRefused("");
                cancel.mutate();
              }}
            >
              {t(cancel.isPending ? "Cancelling..." : "Cancel this order")}
            </Button>
            <Button type="button" variant="outline" className="rounded-full" disabled={cancel.isPending} onClick={() => setOpen(false)}>
              {t("Keep my order")}
            </Button>
          </div>
        </SheetContent>
      </Sheet>
    </>
  );
}
