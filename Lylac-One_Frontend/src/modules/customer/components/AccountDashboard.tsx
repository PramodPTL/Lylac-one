"use client";

import { useQuery } from "@tanstack/react-query";
import { Heart, MapPinned, Package, User } from "lucide-react";
import { Card } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { orderApi } from "@/services";
import { formatMoney } from "@/modules/cart/lib/cartEngine";
import { addressLines, orderDate, orderStatusLabel } from "@/modules/order/lib/orderDetail";
import { orderErrorMessage } from "@/modules/order/lib/orderErrors";
import { usePersistedState } from "@/shared/hooks/usePersistedState";
import { readRefs, WISHLIST_KEY } from "@/modules/saved/lib/savedItems";
import { useSavedProducts } from "@/modules/saved/hooks/useSavedProducts";
import type { Navigate } from "@/lib/appNav";
import type { ReadableCustomer } from "@/types/api";

/** How many recent orders the dashboard lists (customer frontend Phase 3, 3.2). */
export const DASHBOARD_ORDER_COUNT = 3;
/** How many saved products the dashboard shows (3.3). */
export const DASHBOARD_SAVED_COUNT = 4;

/** The account's default address as the dashboard shows it: delivery, else billing (3.7 until 3b). */
export function defaultAddressLines(profile: ReadableCustomer | null | undefined): string[] {
  const delivery = addressLines(profile?.delivery);
  return delivery.length > 1 ? delivery : addressLines(profile?.billing).length > 1 ? addressLines(profile?.billing) : [];
}

function CardTitle({ icon: Icon, children }: { icon: React.ComponentType<{ className?: string }>; children: React.ReactNode }) {
  return (
    <h2 className="font-bold text-sm flex items-center gap-2 mb-2">
      <Icon className="w-4 h-4 text-primary" aria-hidden />
      {children}
    </h2>
  );
}

// The account home (customer frontend Phase 3, 3.1 to 3.4): orders, saved items, the default
// address and the profile, each card loading and failing on its own. Nothing is invented: a card
// with no data says so.
export function AccountDashboard({ profile, onNavigate }: { profile: ReadableCustomer | null | undefined; onNavigate: Navigate }) {
  const orders = useQuery({
    queryKey: ["orders", "dashboard"],
    queryFn: () => orderApi.listOrders({ page: 0, count: DASHBOARD_ORDER_COUNT }),
    staleTime: 30_000,
  });
  const [savedWishlist] = usePersistedState<unknown>(WISHLIST_KEY, []);
  const wishlist = readRefs(savedWishlist);
  const saved = useSavedProducts(wishlist.slice(0, DASHBOARD_SAVED_COUNT));
  const address = defaultAddressLines(profile);
  const name = [profile?.firstName, profile?.lastName].filter(Boolean).join(" ");
  const phone = profile?.billing?.phone?.trim() || "";

  return (
    <div className="grid gap-3 md:grid-cols-2 mt-4" aria-label="Your account">
      <Card className="p-4">
        <CardTitle icon={Package}>Orders</CardTitle>
        {orders.isLoading && <p className="text-sm text-muted-foreground">Loading your orders...</p>}
        {orders.isError && (
          <div className="text-sm text-muted-foreground" role="alert">
            <p>{orderErrorMessage(orders.error, "We couldn't load your orders.")}</p>
            <button type="button" className="font-semibold text-primary" onClick={() => orders.refetch()}>
              Try again
            </button>
          </div>
        )}
        {orders.data && (
          <>
            <p className="text-sm">
              {orders.data.total === 0
                ? "No orders yet."
                : `${orders.data.total} ${orders.data.total === 1 ? "order" : "orders"} in all`}
            </p>
            <ul className="mt-2 divide-y divide-border">
              {orders.data.orders.map((order) => (
                <li key={order.id}>
                  <button
                    type="button"
                    className="w-full py-2 text-left text-sm flex items-center justify-between gap-2"
                    onClick={() => order.id != null && onNavigate("tracking", String(order.id), { store: order.storeCode })}
                  >
                    <span className="min-w-0">
                      <span className="font-medium">#{order.id}</span>
                      <span className="text-muted-foreground">
                        {order.pharmacy ? ` · ${order.pharmacy}` : ""} · {orderDate(order.date)}
                      </span>
                    </span>
                    <span className="flex items-center gap-2 shrink-0">
                      <Badge variant="secondary">{orderStatusLabel(order.status)}</Badge>
                      <span className="font-semibold">{formatMoney(order.total, order.raw?.currency || "INR")}</span>
                    </span>
                  </button>
                </li>
              ))}
            </ul>
            {orders.data.total > 0 && (
              <button type="button" className="mt-1 text-sm font-semibold text-primary" onClick={() => onNavigate("orders")}>
                View all orders
              </button>
            )}
          </>
        )}
      </Card>

      <Card className="p-4">
        <CardTitle icon={Heart}>Wishlist</CardTitle>
        <p className="text-sm">
          {wishlist.length === 0
            ? "Nothing saved yet."
            : `${wishlist.length} saved ${wishlist.length === 1 ? "product" : "products"} on this device`}
        </p>
        {saved.failed && <p className="text-sm text-muted-foreground">Some saved products could not be loaded.</p>}
        {saved.products.length > 0 && (
          <ul className="mt-2 text-sm space-y-1">
            {saved.products.map((product) => (
              <li key={`${product.storeCode}-${product.id}`} className="truncate">
                {product.name}
                {product.storeCode ? <span className="text-muted-foreground"> · {product.storeCode}</span> : null}
              </li>
            ))}
          </ul>
        )}
        {wishlist.length > 0 && (
          <button type="button" className="mt-2 text-sm font-semibold text-primary" onClick={() => onNavigate("wishlist")}>
            View wishlist
          </button>
        )}
      </Card>

      <Card className="p-4">
        <CardTitle icon={MapPinned}>Delivery address</CardTitle>
        {address.length > 0 ? (
          <address className="not-italic text-sm text-muted-foreground">
            {address.map((line) => (
              <div key={line}>{line}</div>
            ))}
          </address>
        ) : (
          <p className="text-sm text-muted-foreground">No saved address yet. Checkout saves the one you use.</p>
        )}
        <button
          type="button"
          className="mt-2 text-sm font-semibold text-primary"
          onClick={() => onNavigate("profile-sub", "addresses")}
        >
          {address.length > 0 ? "Change address" : "Add an address"}
        </button>
      </Card>

      <Card className="p-4">
        <CardTitle icon={User}>Profile</CardTitle>
        <div className="text-sm">
          {name && <div className="font-medium">{name}</div>}
          {profile?.emailAddress && <div className="text-muted-foreground">{profile.emailAddress}</div>}
          {phone && <div className="text-muted-foreground">{phone}</div>}
        </div>
        <button type="button" className="mt-2 text-sm font-semibold text-primary" onClick={() => onNavigate("settings")}>
          Edit profile and password
        </button>
      </Card>
    </div>
  );
}
