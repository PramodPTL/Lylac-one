"use client";

import { useEffect, useState } from "react";
import { Bell, Package } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Header } from "@/modules/customer/components/SettingsView";
import { orderStatusLabel } from "@/modules/order/lib/orderDetail";
import { readStoredSeen, useOrderUpdates } from "../hooks/useOrderUpdates";

const when = (iso: string) => {
  const date = new Date(iso);
  return Number.isNaN(date.getTime())
    ? ""
    : date.toLocaleString("en-IN", { day: "numeric", month: "short", hour: "numeric", minute: "2-digit" });
};

/**
 * Updates about the customer's orders (customer frontend 5.2): every status change of their orders
 * in the last 90 days, newest first, each opening its order. Built from the orders themselves; no
 * offers, reminders or invented messages. Updates newer than the last visit are marked New.
 */
export function NotificationsView({
  onBack,
  onOpenOrder,
  onSignIn,
}: {
  onBack: () => void;
  onOpenOrder: (orderId: number, storeCode: string | null) => void;
  onSignIn: () => void;
}) {
  const updates = useOrderUpdates();
  const { events, markSeen } = updates;
  // What was new when the screen opened stays marked New while it is open; the updates count as
  // seen as soon as they are shown, so the bell's count clears.
  const [seenAtOpen] = useState(readStoredSeen);
  useEffect(() => {
    if (events.length) markSeen();
    // eslint-disable-next-line react-hooks/exhaustive-deps -- mark when more updates are shown
  }, [events.length]);

  return (
    <div className="pb-24 md:pb-8">
      <Header title="Order updates" onBack={onBack} />
      <div className="container py-4 max-w-2xl">
        {!updates.isAuthed ? (
          <div className="rounded-2xl border p-6 text-center" role="status">
            <Bell className="w-8 h-8 mx-auto mb-3 text-muted-foreground" aria-hidden />
            <p className="font-semibold">Sign in to see updates about your orders.</p>
            <Button className="mt-4 rounded-full" onClick={onSignIn}>
              Sign in
            </Button>
          </div>
        ) : updates.failed && !events.length ? (
          <div className="rounded-2xl border p-6 text-center" role="alert">
            <p className="font-semibold">We could not load your order updates.</p>
            <Button variant="outline" className="mt-4 rounded-full" onClick={updates.retry}>
              Try again
            </Button>
          </div>
        ) : updates.loading ? (
          <p className="text-sm text-muted-foreground" role="status">
            Loading your order updates
          </p>
        ) : !events.length ? (
          <div className="rounded-2xl border p-6 text-center" role="status">
            <Package className="w-8 h-8 mx-auto mb-3 text-muted-foreground" aria-hidden />
            <p className="font-semibold">No order updates in the last 90 days.</p>
            <p className="text-sm text-muted-foreground mt-1">When a pharmacy changes one of your orders, it shows here.</p>
          </div>
        ) : (
          <>
            <ul className="space-y-2" aria-label="Order updates">
              {events.map((event) => {
                const isNew = event.id > seenAtOpen;
                const store = event.store?.name || event.store?.code || "Your pharmacy";
                return (
                  <li key={event.id}>
                    <button
                      type="button"
                      className="w-full text-left rounded-xl border p-3 hover:bg-muted/50 flex items-start gap-3"
                      onClick={() => onOpenOrder(event.orderId, event.store?.code ?? null)}
                    >
                      <Package className="w-5 h-5 mt-0.5 shrink-0 text-primary" aria-hidden />
                      <span className="flex-1 min-w-0">
                        <span className="block font-semibold">
                          Order {event.orderId}: {orderStatusLabel(event.status)}
                          {isNew && " "}
                          {isNew && (
                            <span className="ml-1 rounded-full bg-primary px-2 py-0.5 text-xs text-primary-foreground">New</span>
                          )}
                        </span>
                        <span className="block text-sm text-muted-foreground">
                          {store} · {when(event.at)}
                        </span>
                      </span>
                    </button>
                  </li>
                );
              })}
            </ul>
            {updates.hasMore && (
              <Button variant="outline" className="mt-4 w-full rounded-full" disabled={updates.loadingMore} onClick={() => updates.loadMore()}>
                {updates.loadingMore ? "Loading" : "Show older updates"}
              </Button>
            )}
          </>
        )}
      </div>
    </div>
  );
}
