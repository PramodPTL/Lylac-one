"use client";
import { useQuery } from "@tanstack/react-query";
import { ArrowLeft, ChevronRight } from "lucide-react";
import { Card } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { orderApi } from "@/services";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { formatMoney, orderDate, orderStatusLabel } from "@/modules/order/lib/orderDetail";

export function OrdersView({
  onBack,
  onOpenOrder,
}: {
  onBack: () => void;
  onOpenOrder: (id: number | string, storeCode?: string | null) => void;
}) {
  const { isAuthed } = useAuth();
  const ordersQuery = useQuery({
    queryKey: ["orders"],
    queryFn: () => orderApi.listOrders({ count: 25 }),
    enabled: isAuthed,
    retry: false,
  });
  const orders = ordersQuery.data?.orders || [];
  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button aria-label="Back"
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted md:hidden"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">My Orders</h1>
        </div>
      </div>
      <div className="container py-4 space-y-3 max-w-3xl">
        {ordersQuery.isLoading && (
          <div className="py-12 text-center text-muted-foreground">
            Loading orders...
          </div>
        )}
        {!isAuthed && (
          <div className="py-12 text-center text-muted-foreground">
            Sign in to view your orders.
          </div>
        )}
        {isAuthed && ordersQuery.isError && (
          <div className="py-12 text-center text-muted-foreground" role="alert">
            <p>We couldn&apos;t load your orders.</p>
            <button
              type="button"
              className="mt-3 text-sm font-semibold text-primary"
              onClick={() => ordersQuery.refetch()}
            >
              Try again
            </button>
          </div>
        )}
        {isAuthed &&
          !ordersQuery.isLoading &&
          !ordersQuery.isError &&
          orders.length === 0 && (
            <div className="py-12 text-center text-muted-foreground">
              No orders yet.
            </div>
          )}
        {orders.map((o) => (
          <Card
            key={o.id}
            className="p-4 hover:shadow-card transition cursor-pointer"
            onClick={() => o.id != null && onOpenOrder(o.id, o.storeCode)}
          >
            <div className="flex items-center justify-between">
              <div>
                <div className="flex items-center gap-2">
                  <span className="font-bold text-sm">#{o.id}</span>
                  <Badge
                    className={
                      String(o.status).toUpperCase() === "DELIVERED"
                        ? "bg-success text-white"
                        : "bg-secondary text-white"
                    }
                  >
                    {orderStatusLabel(o.status)}
                  </Badge>
                </div>
                <div className="text-sm text-muted-foreground mt-0.5">
                  {o.pharmacy ? `${o.pharmacy} • ` : ""}{o.items} items
                </div>
                <div className="text-xs text-muted-foreground">{orderDate(o.date)}</div>
              </div>
              <div className="text-right">
                <div className="font-bold">{formatMoney(o.total, o.raw?.currency || "INR")}</div>
                <ChevronRight className="w-4 h-4 text-muted-foreground ml-auto mt-1" />
              </div>
            </div>
          </Card>
        ))}
      </div>
    </div>
  );
}
