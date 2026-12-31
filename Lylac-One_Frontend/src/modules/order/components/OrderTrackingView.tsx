"use client";
import { useQuery } from "@tanstack/react-query";
import { ArrowLeft, Check, Phone, Printer } from "lucide-react";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { SmartImage } from "@/shared/components/SmartImage";
import { storePaths } from "@/lib/storeSlug";
import { reportProblemHref } from "@/modules/support/lib/ticketTopics";
import { isActiveOrder } from "@/modules/order/lib/orderDetail";
import { Card } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { orderApi } from "@/services";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { orderDetailView } from "@/modules/order/lib/orderDetail";
import { ReorderButton } from "./ReorderButton";
import { OrderDocuments } from "./OrderDocuments";
import { CancelOrderButton } from "./CancelOrderButton";
import { OrderReviewPanel } from "@/modules/reviews/components/OrderReviewPanel";
import { useT } from "@/i18n/LanguageProvider";

// =============== ORDER DETAIL ===============
// The real order from GET /api/v1/auth/orders/{id} (plan module 5.4), with its progress from
// the order's status history (ADR 0020, plan module 8.10). There is no map or rider location:
// the pharmacy delivers and moves the order through its steps in the admin.
export function OrderTrackingView({
  orderId,
  storeCode,
  onBack,
}: {
  orderId: string | null;
  storeCode?: string | null;
  onBack: () => void;
}) {
  const t = useT();
  const { isAuthed } = useAuth();
  const orderQuery = useQuery({
    queryKey: ["order", orderId, storeCode || null],
    queryFn: () => orderApi.getOrder(orderId!, storeCode),
    enabled: Boolean(orderId) && isAuthed,
    retry: false,
    // While the pharmacy is still working on the order, look again every minute (Phase 4, 4.6).
    refetchInterval: (query) => (isActiveOrder(query.state.data?.status) ? 60_000 : false),
  });
  const order = orderQuery.data?.raw ? orderDetailView(orderQuery.data.raw, undefined, t) : null;
  // lib/api.ts rejects with an ApiError, which carries the status itself.
  const status = (orderQuery.error as { status?: number } | null)?.status;
  let message = "";
  if (!orderId) message = t("No order was chosen.");
  else if (!isAuthed) message = t("Sign in to view this order.");
  else if (orderQuery.isLoading) message = t("Loading your order...");
  else if (status === 404 || (orderQuery.isSuccess && !order)) message = t("We couldn't find this order.");
  else if (status === 401) message = t("Sign in to view this order.");
  else if (orderQuery.isError) message = t("We couldn't load this order. Please try again.");
  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted"
            aria-label={t("Back")}
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">{t("Order details")}</h1>
        </div>
      </div>
      {message || !order ? (
        <div className="container py-12 text-center text-muted-foreground">
          <p>{message || t("We couldn't find this order.")}</p>
          {orderId && isAuthed && !orderQuery.isLoading && (
            <button type="button" className="mt-3 text-sm font-semibold text-primary" onClick={onBack}>
              {t("Back to my orders")}
            </button>
          )}
        </div>
      ) : (
        <div className="container py-4 grid lg:grid-cols-3 gap-6 max-w-5xl">
          <div className="lg:col-span-2 space-y-4">
            <Card className="p-5">
              <div className="flex items-center justify-between gap-3">
                <div>
                  <div className="text-xs text-muted-foreground">{t("Order")}</div>
                  <div className="font-bold">#{order.id}</div>
                  <div className="text-xs text-muted-foreground mt-0.5">
                    {[order.storeName, order.date].filter(Boolean).join(" • ")}
                  </div>
                </div>
                <Badge className="bg-secondary text-white">{order.status}</Badge>
              </div>
              {order.method && <div className="text-sm mt-2">{order.method}</div>}
              {/* Printing gives an order summary; the tax invoice comes from the pharmacy. */}
              <p className="hidden print:block text-xs mt-2">{t("Order summary. This is not a tax invoice.")}</p>
            </Card>
            <Card className="p-5">
              <h3 className="font-bold mb-3" id="order-progress">{t("Progress")}</h3>
              <ol aria-labelledby="order-progress" className="space-y-3">
                {order.timeline.map((step) => (
                  <li
                    key={step.status}
                    aria-current={step.state === "current" ? "step" : undefined}
                    className="flex items-start gap-3"
                  >
                    <span
                      aria-hidden="true"
                      className={`mt-0.5 w-5 h-5 rounded-full flex items-center justify-center shrink-0 ${
                        step.state === "done"
                          ? "bg-primary text-primary-foreground"
                          : step.state === "current"
                            ? "border-2 border-primary bg-background"
                            : "border-2 border-border bg-background"
                      }`}
                    >
                      {step.state === "done" && <Check className="w-3 h-3" />}
                    </span>
                    <div className="text-sm">
                      <div className={step.state === "upcoming" ? "text-muted-foreground" : "font-medium"}>
                        {step.label}
                        <span className="sr-only">
                          {step.state === "done" ? t(", done") : step.state === "current" ? t(", current step") : t(", to come")}
                        </span>
                      </div>
                      {step.time && <div className="text-xs text-muted-foreground">{step.time}</div>}
                    </div>
                  </li>
                ))}
              </ol>
            </Card>
            <Card className="p-5">
              <h3 className="font-bold mb-3">{t("Items")}</h3>
              <ul className="divide-y divide-border">
                {order.items.map((item) => (
                  <li key={item.key} className="flex items-center gap-3 py-2 text-sm">
                    <div className="w-12 h-12 rounded-md bg-muted overflow-hidden shrink-0 print:hidden">
                      <SmartImage src={item.image} alt="" className="w-full h-full object-cover" sizes="48px" />
                    </div>
                    <div className="flex-1 min-w-0">
                      <div className="font-medium">{item.name}</div>
                      {item.unit && <div className="text-xs text-muted-foreground">{item.unit}</div>}
                      {item.sku && item.sku !== item.name && (
                        <div className="text-xs text-muted-foreground">{item.sku}</div>
                      )}
                      <div className="text-xs text-muted-foreground">
                        {t("Qty {quantity}", { quantity: item.quantity })}
                        {item.price ? ` × ${item.price}` : ""}
                      </div>
                    </div>
                    <div className="text-right">
                      {item.subTotal && <div className="font-medium">{item.subTotal}</div>}
                      {item.discount && <div className="text-xs text-muted-foreground">{t("Offer −{discount}", { discount: item.discount })}</div>}
                    </div>
                  </li>
                ))}
              </ul>
            </Card>
            {order.comments && (
              <Card className="p-5">
                <h3 className="font-bold mb-2">{t("Your note")}</h3>
                <p className="text-sm text-muted-foreground">{order.comments}</p>
              </Card>
            )}
          </div>
          <div className="space-y-4">
            <Card className="p-5">
              <h3 className="font-bold mb-3">{t("Bill")}</h3>
              <div className="space-y-1.5 text-sm">
                {order.totals.map((line) => (
                  <div
                    key={line.code}
                    className={`flex justify-between ${line.grand ? "font-bold pt-2 border-t border-border" : ""}`}
                  >
                    <span>{line.label}</span>
                    <span>{line.amount}</span>
                  </div>
                ))}
              </div>
              {order.offer && (
                <p className="text-sm mt-3 rounded-lg bg-muted px-3 py-2">
                  {t.rich("Code {code}: you saved {amount}.", {
                    code: <span className="font-mono font-bold">{order.offer.code}</span>,
                    amount: order.offer.saving,
                  })}
                  {order.offer.released && t(" The order was cancelled, so the code can be used again.")}
                </p>
              )}
              {order.payment && (
                <div className="text-xs text-muted-foreground mt-3">
                  {t("Payment: {payment}", { payment: order.payment })}
                </div>
              )}
            </Card>
            {order.storeCode && order.id != null && (
              <OrderReviewPanel
                review={orderQuery.data?.raw.review}
                orderId={Number(order.id)}
                storeCode={order.storeCode}
                storeName={order.storeName || t("the pharmacy")}
                onChanged={() => orderQuery.refetch()}
              />
            )}
            {order.storeCode && order.id != null && (
              <div className="print:hidden empty:hidden">
                <CancelOrderButton
                  allowed={order.canCancel}
                  orderId={order.id}
                  storeCode={order.storeCode}
                  storeName={order.storeName}
                  storePhone={order.storePhone}
                  onChanged={() => orderQuery.refetch()}
                />
              </div>
            )}
            {order.storeCode && order.id != null && (
              <OrderDocuments
                orderId={order.id}
                storeCode={order.storeCode}
                storeName={order.storeName}
                invoice={order.invoice}
                creditNote={order.creditNote}
              />
            )}
            {order.storeCode && order.items.some((item) => item.sku) && (
              <div className="print:hidden">
                <ReorderButton
                  storeCode={order.storeCode}
                  storeName={order.storeName}
                  lines={order.items}
                  acceptingOrders={orderQuery.data?.raw.store?.profile?.acceptingOrders}
                />
              </div>
            )}
            <Card className="p-5 print:hidden">
              <h3 className="font-bold mb-2">{order.storeName || t("The pharmacy")}</h3>
              <div className="flex flex-col gap-2 text-sm">
                {order.storePhone && (
                  <a href={`tel:${order.storePhone.replace(/[^\d+]/g, "")}`} className="inline-flex items-center gap-2 text-primary font-semibold">
                    <Phone className="w-4 h-4" aria-hidden /> {" "}{t("Call {storePhone}", { storePhone: order.storePhone })}
                  </a>
                )}
                {order.storeWhatsapp && (
                  <a
                    href={`https://wa.me/${order.storeWhatsapp.replace(/\D/g, "")}`}
                    target="_blank"
                    rel="noreferrer"
                    className="text-primary font-semibold"
                  >
                    {t("Message on WhatsApp")}
                  </a>
                )}
                {order.storeSlug && (
                  <Link href={storePaths.home(order.storeSlug)} className="text-primary font-semibold">
                    {t("Visit the pharmacy's page")}
                  </Link>
                )}
                <Link href={reportProblemHref({ id: order.id, pharmacyName: order.storeName })} className="text-primary font-semibold">
                  {t("Report a problem")}
                </Link>
                <Button type="button" variant="outline" size="sm" className="rounded-full w-fit" onClick={() => window.print()}>
                  <Printer className="w-4 h-4 mr-1" aria-hidden /> {" "}{t("Print order summary")}
                </Button>
              </div>
            </Card>
            {order.delivery.length > 0 && (
              <Card className="p-5">
                <h3 className="font-bold mb-2">{t("Delivery address")}</h3>
                <div className="text-sm text-muted-foreground space-y-0.5">
                  {order.delivery.map((line, i) => (
                    <div key={i}>{line}</div>
                  ))}
                </div>
              </Card>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
