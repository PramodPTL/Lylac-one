"use client";
import { useQuery } from "@tanstack/react-query";
import { ArrowLeft, Check } from "lucide-react";
import { Card } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { orderApi } from "@/services";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { orderDetailView } from "@/modules/order/lib/orderDetail";
import { ReorderButton } from "./ReorderButton";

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
  const { isAuthed } = useAuth();
  const orderQuery = useQuery({
    queryKey: ["order", orderId, storeCode || null],
    queryFn: () => orderApi.getOrder(orderId!, storeCode),
    enabled: Boolean(orderId) && isAuthed,
    retry: false,
  });
  const order = orderQuery.data?.raw ? orderDetailView(orderQuery.data.raw) : null;
  // lib/api.ts rejects with an ApiError, which carries the status itself.
  const status = (orderQuery.error as { status?: number } | null)?.status;
  let message = "";
  if (!orderId) message = "No order was chosen.";
  else if (!isAuthed) message = "Sign in to view this order.";
  else if (orderQuery.isLoading) message = "Loading your order...";
  else if (status === 404 || (orderQuery.isSuccess && !order)) message = "We couldn't find this order.";
  else if (status === 401) message = "Sign in to view this order.";
  else if (orderQuery.isError) message = "We couldn't load this order. Please try again.";
  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted"
            aria-label="Back"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">Order details</h1>
        </div>
      </div>
      {message || !order ? (
        <div className="container py-12 text-center text-muted-foreground">
          {message || "We couldn't find this order."}
        </div>
      ) : (
        <div className="container py-4 grid lg:grid-cols-3 gap-6 max-w-5xl">
          <div className="lg:col-span-2 space-y-4">
            <Card className="p-5">
              <div className="flex items-center justify-between gap-3">
                <div>
                  <div className="text-xs text-muted-foreground">Order</div>
                  <div className="font-bold">#{order.id}</div>
                  <div className="text-xs text-muted-foreground mt-0.5">
                    {[order.storeName, order.date].filter(Boolean).join(" • ")}
                  </div>
                </div>
                <Badge className="bg-secondary text-white">{order.status}</Badge>
              </div>
            </Card>
            <Card className="p-5">
              <h3 className="font-bold mb-3" id="order-progress">Progress</h3>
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
                          {step.state === "done" ? ", done" : step.state === "current" ? ", current step" : ", to come"}
                        </span>
                      </div>
                      {step.time && <div className="text-xs text-muted-foreground">{step.time}</div>}
                    </div>
                  </li>
                ))}
              </ol>
            </Card>
            <Card className="p-5">
              <h3 className="font-bold mb-3">Items</h3>
              <ul className="divide-y divide-border">
                {order.items.map((item) => (
                  <li key={item.key} className="flex items-center justify-between py-2 text-sm">
                    <div>
                      <div className="font-medium">{item.name}</div>
                      {item.sku && item.sku !== item.name && (
                        <div className="text-xs text-muted-foreground">{item.sku}</div>
                      )}
                    </div>
                    <div className="text-muted-foreground">Qty {item.quantity}</div>
                  </li>
                ))}
              </ul>
            </Card>
            {order.comments && (
              <Card className="p-5">
                <h3 className="font-bold mb-2">Your note</h3>
                <p className="text-sm text-muted-foreground">{order.comments}</p>
              </Card>
            )}
          </div>
          <div className="space-y-4">
            <Card className="p-5">
              <h3 className="font-bold mb-3">Bill</h3>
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
              {order.payment && (
                <div className="text-xs text-muted-foreground mt-3">
                  Payment: {order.payment}
                </div>
              )}
            </Card>
            {order.storeCode && order.items.some((item) => item.sku) && (
              <ReorderButton storeCode={order.storeCode} storeName={order.storeName} lines={order.items} />
            )}
            {order.delivery.length > 0 && (
              <Card className="p-5">
                <h3 className="font-bold mb-2">Delivery address</h3>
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
