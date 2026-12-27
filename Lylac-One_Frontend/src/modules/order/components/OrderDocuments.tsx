"use client";

import { useState } from "react";
import { FileText } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { orderApi } from "@/services";
import type { OrderDocumentKind } from "../services/order.service";
import type { OrderDocumentView } from "../lib/orderDetail";
import { orderErrorMessage } from "../lib/orderErrors";
import { useT } from "@/i18n/LanguageProvider";

/** Saves a downloaded file in the browser under its name. */
function saveFile(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

// The order's tax documents (customer frontend Phase 4, 4.2; N3): the pharmacy's GST invoice once
// it sent or handed over the order, and the credit note when an invoiced order was cancelled. A
// store that is not on the ERP issues no invoice online (decision D7), so the customer is told to
// ask the pharmacy for a bill.
export function OrderDocuments({
  orderId,
  storeCode,
  storeName,
  invoice,
  creditNote,
}: {
  orderId: number | string;
  storeCode: string;
  storeName: string;
  invoice: OrderDocumentView;
  creditNote: OrderDocumentView;
}) {
  const t = useT();
  const [busy, setBusy] = useState<OrderDocumentKind | null>(null);

  const download = async (kind: OrderDocumentKind, number: string) => {
    setBusy(kind);
    try {
      const { blob, fileName } = await orderApi.downloadOrderDocument(orderId, storeCode, kind, number);
      saveFile(blob, fileName);
    } catch (error) {
      toast.error(
        (error as { status?: number } | null)?.status === 404
          ? t("This document is not available yet.")
          : t(orderErrorMessage(error, t("We couldn't download this document. Please try again."))),
      );
    } finally {
      setBusy(null);
    }
  };

  return (
    <Card className="p-5 print:hidden">
      <h3 className="font-bold mb-2">{t("Invoice")}</h3>
      <div className="flex flex-col gap-2 text-sm">
        {invoice.state === "none" && (
          <p className="text-muted-foreground">
            {t("{storeName} does not issue invoices online. Ask the pharmacy for a bill.", { storeName: storeName || t("This pharmacy") })}
          </p>
        )}
        {invoice.state === "pending" && (
          <p className="text-muted-foreground">
            {t("The invoice is issued when the pharmacy sends or hands over your order.")}
          </p>
        )}
        {invoice.state === "ready" && (
          <Button
            type="button"
            variant="outline"
            size="sm"
            className="h-auto min-h-8 w-fit max-w-full whitespace-normal rounded-full py-1.5 text-left"
            disabled={busy !== null}
            onClick={() => download("invoice", invoice.number)}
          >
            <FileText className="w-4 h-4 mr-1" aria-hidden />
            {busy === "invoice" ? t("Downloading...") : t("Download tax invoice {number}", { number: invoice.number }).trim()}
          </Button>
        )}
        {creditNote.state === "ready" && (
          <>
            <p className="text-muted-foreground">
              {t("This order was cancelled after it was invoiced, so the pharmacy issued a credit note that cancels the invoice.")}
            </p>
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="h-auto min-h-8 w-fit max-w-full whitespace-normal rounded-full py-1.5 text-left"
              disabled={busy !== null}
              onClick={() => download("credit-note", creditNote.number)}
            >
              <FileText className="w-4 h-4 mr-1" aria-hidden />
              {busy === "credit-note" ? t("Downloading...") : t("Download credit note {number}", { number: creditNote.number }).trim()}
            </Button>
          </>
        )}
      </div>
    </Card>
  );
}
