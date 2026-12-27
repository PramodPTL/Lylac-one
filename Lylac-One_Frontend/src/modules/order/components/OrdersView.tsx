"use client";
import { useEffect, useRef } from "react";
import { useInfiniteQuery } from "@tanstack/react-query";
import { ArrowLeft, ChevronRight } from "lucide-react";
import { Card } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { orderApi } from "@/services";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { formatMoney, orderDate, orderStatusLabel } from "@/modules/order/lib/orderDetail";
import {
  NO_ORDER_FILTERS,
  ORDER_GROUP_LABELS,
  ORDER_STATUS_GROUPS,
  orderFilterParams,
  type OrderFilters,
  type OrderStatusGroup,
} from "@/modules/order/lib/orderFilters";
import { orderErrorMessage } from "@/modules/order/lib/orderErrors";
import { useT } from "@/i18n/LanguageProvider";

export const ORDERS_PAGE_SIZE = 20;

const GROUPS: (OrderStatusGroup | "")[] = ["", ...(Object.keys(ORDER_STATUS_GROUPS) as OrderStatusGroup[])];

// The customer's orders at every pharmacy (customer frontend Phase 4, 4.4): pages of 20 with
// "Load more", and status and pharmacy filters that the API applies, kept in the address.
export function OrdersView({
  onBack,
  onOpenOrder,
  filters = NO_ORDER_FILTERS,
  onFiltersChange,
}: {
  onBack: () => void;
  onOpenOrder: (id: number | string, storeCode?: string | null) => void;
  filters?: OrderFilters;
  onFiltersChange?: (filters: OrderFilters) => void;
}) {
  const t = useT();
  const { isAuthed } = useAuth();
  const ordersQuery = useInfiniteQuery({
    queryKey: ["orders", filters],
    queryFn: ({ pageParam }) =>
      orderApi.listOrders({ page: pageParam, count: ORDERS_PAGE_SIZE, ...orderFilterParams(filters) }),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.page + 1 < last.totalPages ? last.page + 1 : undefined),
    enabled: isAuthed,
    retry: false,
  });
  const pages = ordersQuery.data?.pages || [];
  const orders = pages.flatMap((page) => page.orders);
  const total = pages[0]?.total ?? 0;
  // The pharmacies the customer has ordered from, as far as the loaded orders show.
  const pharmacies = new Map<string, string>();
  for (const order of orders) if (order.storeCode) pharmacies.set(order.storeCode, order.pharmacy || order.storeCode);
  if (filters.pharmacy && !pharmacies.has(filters.pharmacy)) pharmacies.set(filters.pharmacy, filters.pharmacy);
  const filtered = Boolean(filters.group || filters.pharmacy);
  // The filters prop changes only once the address has, which can be after the next click, so a
  // change builds on the last filters asked for, not on the ones this render was given.
  const requested = useRef(filters);
  useEffect(() => {
    requested.current = filters;
  }, [filters]);
  const change = (patch: Partial<OrderFilters>) => {
    const next = { ...requested.current, ...patch };
    requested.current = next;
    onFiltersChange?.(next);
  };

  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button aria-label={t("Back")}
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted md:hidden"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">{t("My Orders")}</h1>
        </div>
      </div>
      <div className="container py-4 space-y-3 max-w-3xl">
        {isAuthed && onFiltersChange && (
          <div className="flex flex-wrap items-center gap-2" role="group" aria-label={t("Filter orders")}>
            {GROUPS.map((group) => (
              <button
                key={group || "all"}
                type="button"
                aria-pressed={filters.group === group}
                onClick={() => change({ group })}
                className={`rounded-full border px-3 py-1 text-sm ${filters.group === group ? "bg-primary text-primary-foreground border-primary" : ""}`}
              >
                {t(ORDER_GROUP_LABELS[group])}
              </button>
            ))}
            {pharmacies.size > 0 && (
              <label className="inline-flex items-center gap-2 text-sm ml-auto">
                <span className="font-semibold">{t("Pharmacy")}</span>
                <select
                  className="h-9 rounded-full border bg-background px-3"
                  value={filters.pharmacy}
                  onChange={(event) => change({ pharmacy: event.target.value })}
                >
                  <option value="">{t("All pharmacies")}</option>
                  {[...pharmacies].map(([code, name]) => (
                    <option key={code} value={code}>
                      {name}
                    </option>
                  ))}
                </select>
              </label>
            )}
          </div>
        )}
        {ordersQuery.isLoading && (
          <div className="py-12 text-center text-muted-foreground">
            {t("Loading orders...")}
          </div>
        )}
        {!isAuthed && (
          <div className="py-12 text-center text-muted-foreground">
            {t("Sign in to view your orders.")}
          </div>
        )}
        {isAuthed && ordersQuery.isError && (
          <div className="py-12 text-center text-muted-foreground" role="alert">
            <p>{t(orderErrorMessage(ordersQuery.error, t("We couldn't load your orders.")))}</p>
            <button
              type="button"
              className="mt-3 text-sm font-semibold text-primary"
              onClick={() => ordersQuery.refetch()}
            >
              {t("Try again")}
            </button>
          </div>
        )}
        {isAuthed &&
          !ordersQuery.isLoading &&
          !ordersQuery.isError &&
          orders.length === 0 && (
            <div className="py-12 text-center text-muted-foreground">
              {t(filtered ? "No orders match these filters." : "No orders yet.")}
              {filtered && onFiltersChange && (
                <div>
                  <button type="button" className="mt-3 text-sm font-semibold text-primary" onClick={() => onFiltersChange(NO_ORDER_FILTERS)}>
                    {t("Show all orders")}
                  </button>
                </div>
              )}
            </div>
          )}
        {isAuthed && total > 0 && (
          <p className="text-sm text-muted-foreground">
            {t(total === 1 ? "{count} of {total} order" : "{count} of {total} orders", { count: orders.length, total })}
          </p>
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
                    {orderStatusLabel(o.status, t)}
                  </Badge>
                </div>
                <div className="text-sm text-muted-foreground mt-0.5">
                  {o.pharmacy ? `${o.pharmacy} • ` : ""}{t(o.items === 1 ? "{items} item" : "{items} items", { items: o.items })}
                </div>
                <div className="text-xs text-muted-foreground">{orderDate(o.date, t)}</div>
              </div>
              <div className="text-right">
                <div className="font-bold">{formatMoney(o.total, o.raw?.currency || "INR")}</div>
                <ChevronRight className="w-4 h-4 text-muted-foreground ml-auto mt-1" />
              </div>
            </div>
          </Card>
        ))}
        {ordersQuery.hasNextPage && (
          <Button
            variant="outline"
            className="w-full rounded-full"
            disabled={ordersQuery.isFetchingNextPage}
            onClick={() => ordersQuery.fetchNextPage()}
          >
            {t(ordersQuery.isFetchingNextPage ? "Loading..." : "Load more orders")}
          </Button>
        )}
      </div>
    </div>
  );
}
