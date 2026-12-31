import { msg } from "@/i18n/translate";

// Filters of the customer's order history (customer frontend Phase 4, 4.4). They live in the
// address (/account/orders?status=active&pharmacy=CITYCARE) and are applied by the API
// (GET /api/v1/auth/customer/orders?status=&pharmacy=), so they hold across pages.

export const ORDER_STATUS_GROUPS = {
  active: ["ORDERED", "PROCESSED", "OUT_FOR_DELIVERY", "READY_FOR_PICKUP"],
  completed: ["DELIVERED"],
  cancelled: ["CANCELED", "REFUNDED"],
} as const;

export type OrderStatusGroup = keyof typeof ORDER_STATUS_GROUPS;

export const ORDER_GROUP_LABELS: Record<OrderStatusGroup | "", string> = {
  "": msg("All"),
  active: msg("Active"),
  completed: msg("Delivered"),
  cancelled: msg("Cancelled"),
};

export interface OrderFilters {
  group: OrderStatusGroup | "";
  /** A store code, or "" for every pharmacy. */
  pharmacy: string;
}

export const NO_ORDER_FILTERS: OrderFilters = { group: "", pharmacy: "" };

type Param = string | null | undefined;

export function parseOrderFilters(get: (key: string) => Param): OrderFilters {
  const status = (get("status") || "").trim().toLowerCase();
  const pharmacy = (get("pharmacy") || "").trim();
  return {
    group: status in ORDER_STATUS_GROUPS ? (status as OrderStatusGroup) : "",
    // Store codes are letters, digits, dashes and underscores.
    pharmacy: /^[A-Za-z0-9_-]{1,100}$/.test(pharmacy) ? pharmacy : "",
  };
}

/** The address of the orders screen with these filters. */
export function ordersHref(filters: OrderFilters): string {
  const params = new URLSearchParams();
  if (filters.group) params.set("status", filters.group);
  if (filters.pharmacy) params.set("pharmacy", filters.pharmacy);
  const query = params.toString();
  return query ? `/account/orders?${query}` : "/account/orders";
}

/** The API parameters of these filters. */
export function orderFilterParams(filters: OrderFilters): { status?: string; pharmacy?: string } {
  return {
    status: filters.group ? ORDER_STATUS_GROUPS[filters.group].join(",") : undefined,
    pharmacy: filters.pharmacy || undefined,
  };
}
