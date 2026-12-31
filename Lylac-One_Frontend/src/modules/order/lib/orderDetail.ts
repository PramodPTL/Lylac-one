import type { Address, ReadableOrder, ReadableOrderStep, ReadableOrderTotal } from "@/types/api";
import { formatMoney, totalLines } from "@/modules/cart/lib/cartEngine";
import { paymentLabel } from "./checkout";
import { type Translate, english, msg } from "@/i18n/translate";
import { soldAsText } from "@/modules/product/lib/productInfo";

const STATUS_LABELS: Record<string, string> = {
  ORDERED: msg("Order placed"),
  PROCESSED: msg("Being prepared"),
  OUT_FOR_DELIVERY: msg("Out for delivery"),
  READY_FOR_PICKUP: msg("Ready for pickup"),
  DELIVERED: msg("Delivered"),
  SHIPPED: msg("On the way"),
  CANCELED: msg("Cancelled"),
  REFUNDED: msg("Refunded"),
  PREPARED: msg("Ready"),
  INITIATED: msg("Awaiting payment"),
};

/** The backend's order status in the customer's words. */
export function orderStatusLabel(status: string | null | undefined, t: Translate = english): string {
  if (!status) return t("Unknown");
  const key = String(status).toUpperCase();
  return (STATUS_LABELS[key] && t(STATUS_LABELS[key])) || key.charAt(0) + key.slice(1).toLowerCase().replace(/_/g, " ");
}

/** The order date as a short day, e.g. 18 Dec 2026; empty when the backend sent none. */
export function orderDate(value: string | number | null | undefined, t: Translate = english): string {
  if (value === null || value === undefined || value === "") return "";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return date.toLocaleDateString(t.locale, { day: "numeric", month: "short", year: "numeric", timeZone: "UTC" });
}

/** An address as display lines: name, street, city and postal code, phone. */
export function addressLines(address: Address | null | undefined): string[] {
  if (!address) return [];
  const name = [address.firstName, address.lastName].filter(Boolean).join(" ");
  const place = [address.city, address.stateProvince, address.postalCode].filter(Boolean).join(", ");
  return [name, address.address, place, address.phone].filter((line): line is string => Boolean(line && line.trim()));
}

export type TimelineState = "done" | "current" | "upcoming";

export interface TimelineStep {
  status: string;
  label: string;
  /** When the order reached the step, e.g. "18 Dec, 3:45 pm"; empty when not reached or unknown. */
  time: string;
  state: TimelineState;
}

const DELIVERY_PATH = ["ORDERED", "PROCESSED", "OUT_FOR_DELIVERY", "DELIVERED"];
const PICKUP_PATH = ["ORDERED", "PROCESSED", "READY_FOR_PICKUP", "DELIVERED"];
const FINAL = new Set(["CANCELED", "REFUNDED"]);

/** A step's time as a short day and clock time; empty when there is none. */
export function stepTime(value: string | null | undefined, timeZone?: string, t: Translate = english): string {
  if (!value) return "";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "";
  return date.toLocaleString(t.locale, {
    day: "numeric",
    month: "short",
    hour: "numeric",
    minute: "2-digit",
    hour12: true,
    timeZone,
  });
}

/**
 * The order's progress (ADR 0020): the pickup path when the order was ever ready for pickup,
 * otherwise the delivery path. Steps before the current one are done and the ones after it are
 * still to come; a delivered order has every step done. A cancelled or refunded order shows the steps it reached, then that end.
 */
export function orderTimeline(
  currentStatus: string | null | undefined,
  history: ReadableOrderStep[] | null | undefined,
  timeZone?: string,
  t: Translate = english,
): TimelineStep[] {
  const reached = (history || [])
    .filter((step) => step && step.status)
    .map((step) => ({ status: String(step.status).toUpperCase(), date: step.date ?? null, byCustomer: step.byCustomer === true }));
  const current = (currentStatus ? String(currentStatus).toUpperCase() : reached.at(-1)?.status) || "ORDERED";
  const pickup = current === "READY_FOR_PICKUP" || reached.some((step) => step.status === "READY_FOR_PICKUP");
  const path = pickup ? PICKUP_PATH : DELIVERY_PATH;
  // The latest time the order reached each status (a failed delivery can reach PROCESSED twice).
  const timeOf = (status: string) => {
    const hits = reached.filter((step) => step.status === status);
    return stepTime(hits.at(-1)?.date, timeZone, t);
  };
  // A cancellation the customer made themselves reads as theirs (Phase 4, 4.6 and 4.3).
  const byCustomer = reached.some((step) => step.status === "CANCELED" && step.byCustomer);
  const label = (status: string) =>
    pickup && status === "DELIVERED"
      ? t("Collected")
      : status === "CANCELED" && byCustomer
        ? t("Cancelled by you")
        : orderStatusLabel(status, t);

  if (FINAL.has(current)) {
    const seen = path.filter((status) => reached.some((step) => step.status === status));
    return [
      ...seen.map((status) => ({ status, label: label(status), time: timeOf(status), state: "done" as const })),
      { status: current, label: label(current), time: timeOf(current), state: "current" as const },
    ];
  }
  const at = Math.max(0, path.indexOf(current));
  return path.map((status, index) => ({
    status,
    label: label(status),
    time: index <= at ? timeOf(status) : "",
    // Delivered (or collected) ends the path, so it is ticked rather than shown as in progress.
    state: index < at || current === "DELIVERED" && status === current ? "done" : index === at ? "current" : "upcoming",
  }));
}

export interface OrderDetailView {
  id: number | null | undefined;
  status: string;
  date: string;
  storeName: string;
  storeCode: string | null;
  items: {
    key: string; name: string; sku: string; quantity: number; image: string | null; price: string; subTotal: string;
    /** What one ordered item is, such as "1 strip · 12 tablets"; empty without unit setup (units plan, phase 5). */
    unit: string;
    /** The line's share of the offer, e.g. "₹10.00"; empty without one (storefront plan R3). */
    discount: string;
  }[];
  /** The offer the order used, or null. */
  offer: { code: string; title: string; saving: string; released: boolean } | null;
  /** "Delivery" or "Pickup at the pharmacy"; empty when the order does not say. */
  method: string;
  /** The pharmacy's phone, for "Contact pharmacy"; empty when it has none. */
  storePhone: string;
  /** The pharmacy's WhatsApp number from its profile, or "". */
  storeWhatsapp: string;
  storeSlug: string | null;
  /** Still moving (not delivered, cancelled or refunded), so worth refreshing. */
  active: boolean;
  totals: { code: string; label: string; amount: string; grand: boolean }[];
  payment: string;
  delivery: string[];
  comments: string;
  timeline: TimelineStep[];
  /**
   * The GST invoice (4.2): "none" when the store does not issue invoices online (not on the ERP),
   * "pending" until the pharmacy sends or hands over the order, "ready" with its number.
   */
  invoice: OrderDocumentView;
  /** The credit note of an invoiced order that was cancelled (N3); "none" when there is none. */
  creditNote: OrderDocumentView;
  /** The customer may cancel it themselves: only while it is placed and not yet being prepared (D6). */
  canCancel: boolean;
}

export interface OrderDocumentView {
  state: "none" | "pending" | "ready";
  number: string;
}

/** The state of one tax document on the order detail. */
export function orderDocumentView(document: ReadableOrder["invoice"]): OrderDocumentView {
  if (!document) return { state: "none", number: "" };
  if (!document.available) return { state: "pending", number: "" };
  return { state: "ready", number: document.number?.trim() || "" };
}

const ACTIVE = new Set(["ORDERED", "PROCESSED", "OUT_FOR_DELIVERY", "READY_FOR_PICKUP"]);

/** An order the pharmacy is still working on. */
export function isActiveOrder(status: string | null | undefined): boolean {
  return ACTIVE.has(String(status || "").toUpperCase());
}

/** Decided D6: a customer cancels only an order that is still placed, and the order's steps allow it. */
export function canCustomerCancel(order: Pick<ReadableOrder, "orderStatus" | "nextStatuses">): boolean {
  return String(order.orderStatus || "").toUpperCase() === "ORDERED" && (order.nextStatuses || []).includes("CANCELED");
}

/** How the customer gets the order, from its deliveryMethod attribute (ADR 0020). */
export function deliveryMethodLabel(order: Pick<ReadableOrder, "attributes">, t: Translate = english): string {
  const value = (order.attributes || []).find((attribute) => attribute.key === "deliveryMethod")?.value;
  const method = String(value || "").toUpperCase();
  if (method === "PICKUP") return t("Pickup at the pharmacy");
  if (method === "DELIVERY") return t("Delivery");
  return "";
}

/** What the order detail screen shows, from GET /api/v1/auth/orders/{id}. */
export function orderDetailView(order: ReadableOrder, timeZone?: string, t: Translate = english): OrderDetailView {
  const totals: ReadableOrderTotal[] = order.totals?.length
    ? order.totals
    : order.total
      ? [order.total]
      : [];
  const totalValue = (code: string) => totals.find((line) => line.code === code)?.value ?? 0;
  return {
    id: order.id,
    status: orderStatusLabel(order.orderStatus, t),
    date: orderDate(order.datePurchased, t),
    storeName: order.store?.name || order.store?.code || "",
    storeCode: order.store?.code ?? null,
    items: (order.products || []).map((line, index) => ({
      key: String(line.id ?? index),
      name: line.productName || line.product?.description?.name || line.sku || line.product?.sku || t("Item"),
      sku: line.sku || line.product?.sku || "",
      quantity: line.orderedQuantity ?? 1,
      unit: soldAsText(line.soldAs, t),
      image: line.image || null,
      // Display strings from the backend, e.g. "₹30.00"; empty when it sent none.
      price: line.price || "",
      subTotal: line.subTotal || "",
      discount: line.discount && line.discount > 0 ? formatMoney(line.discount, order.currency) : "",
    })),
    offer: order.offer?.code
      ? {
          code: order.offer.code,
          title: order.offer.title || "",
          saving: formatMoney(order.offer.discount ?? 0, order.currency),
          released: String(order.offer.status || "").toUpperCase() === "RELEASED",
        }
      : null,
    method: deliveryMethodLabel(order, t),
    storePhone: order.store?.phone?.trim() || "",
    storeWhatsapp: order.store?.profile?.whatsappNumber?.trim() || "",
    storeSlug: order.store?.profile?.slug || null,
    active: isActiveOrder(order.orderStatus),
    invoice: orderDocumentView(order.invoice),
    canCancel: canCustomerCancel(order),
    // A credit note is only ever "ready" or absent.
    creditNote: order.creditNote?.available ? orderDocumentView(order.creditNote) : { state: "none", number: "" },
    totals: totalLines(
      {
        totals: totals.map((line) => ({ ...line, text: null })),
        subtotal: totalValue("order.total.subtotal"),
        total: totalValue("order.total.total"),
      },
      order.currency,
      t,
    ),
    payment: order.paymentModule ? t(paymentLabel({ code: order.paymentModule }).label) : "",
    delivery: addressLines(order.delivery || order.billing),
    comments: order.comments || "",
    timeline: orderTimeline(order.orderStatus, order.statusHistory, timeZone, t),
  };
}

export { formatMoney };
