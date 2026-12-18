import type { Address, ReadableOrder, ReadableOrderTotal } from "@/types/api";
import { formatMoney, totalLines } from "@/modules/cart/lib/cartEngine";
import { paymentLabel } from "./checkout";

const STATUS_LABELS: Record<string, string> = {
  ORDERED: "Order placed",
  PROCESSED: "Being prepared",
  DELIVERED: "Delivered",
  SHIPPED: "On the way",
  CANCELED: "Cancelled",
  REFUNDED: "Refunded",
  PREPARED: "Ready",
  INITIATED: "Awaiting payment",
};

/** The backend's order status in the customer's words. */
export function orderStatusLabel(status: string | null | undefined): string {
  if (!status) return "Unknown";
  const key = String(status).toUpperCase();
  return STATUS_LABELS[key] || key.charAt(0) + key.slice(1).toLowerCase().replace(/_/g, " ");
}

/** The order date as a short day, e.g. 18 Dec 2026; empty when the backend sent none. */
export function orderDate(value: string | number | null | undefined): string {
  if (value === null || value === undefined || value === "") return "";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return date.toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric", timeZone: "UTC" });
}

/** An address as display lines: name, street, city and postal code, phone. */
export function addressLines(address: Address | null | undefined): string[] {
  if (!address) return [];
  const name = [address.firstName, address.lastName].filter(Boolean).join(" ");
  const place = [address.city, address.stateProvince, address.postalCode].filter(Boolean).join(", ");
  return [name, address.address, place, address.phone].filter((line): line is string => Boolean(line && line.trim()));
}

export interface OrderDetailView {
  id: number | null | undefined;
  status: string;
  date: string;
  storeName: string;
  storeCode: string | null;
  items: { key: string; name: string; sku: string; quantity: number }[];
  totals: { code: string; label: string; amount: string; grand: boolean }[];
  payment: string;
  delivery: string[];
  comments: string;
}

/** What the order detail screen shows, from GET /api/v1/auth/orders/{id}. */
export function orderDetailView(order: ReadableOrder): OrderDetailView {
  const totals: ReadableOrderTotal[] = order.totals?.length
    ? order.totals
    : order.total
      ? [order.total]
      : [];
  const totalValue = (code: string) => totals.find((line) => line.code === code)?.value ?? 0;
  return {
    id: order.id,
    status: orderStatusLabel(order.orderStatus),
    date: orderDate(order.datePurchased),
    storeName: order.store?.name || order.store?.code || "",
    storeCode: order.store?.code ?? null,
    items: (order.products || []).map((line, index) => ({
      key: String(line.id ?? index),
      name: line.productName || line.product?.description?.name || line.sku || line.product?.sku || "Item",
      sku: line.sku || line.product?.sku || "",
      quantity: line.orderedQuantity ?? 1,
    })),
    totals: totalLines(
      {
        totals: totals.map((line) => ({ ...line, text: null })),
        subtotal: totalValue("order.total.subtotal"),
        total: totalValue("order.total.total"),
      },
      order.currency,
    ),
    payment: order.paymentModule ? paymentLabel({ code: order.paymentModule }).label : "",
    delivery: addressLines(order.delivery || order.billing),
    comments: order.comments || "",
  };
}

export { formatMoney };
