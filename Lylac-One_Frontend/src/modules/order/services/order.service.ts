import api from '@/lib/api';
import { cartBase, cartStoreParams } from '@/modules/cart/services/cart.service';
import type { PaymentMethod } from '../lib/checkout';
import type {
  ReadableDeliveryOptions,
  ReadableOrder,
  ReadableOrderConfirmation,
  ReadableOrderList,
  ReadableOrderProduct,
  ReadableShippingSummary,
  ReadableTransaction,
} from '@/types/api';
import { msg } from "@/i18n/translate";

export interface CartCallArgs<P = Record<string, unknown>> {
  code: string;
  authed?: boolean;
  payload?: P;
  /** The cart's store; defaults to the store the cart was created in. */
  store?: string | null;
}

// POST /api/v1/cart/{code}/checkout (guest) or /api/v1/auth/cart/{code}/checkout (authed)
export async function checkoutCart({ code, authed = false, payload = {}, store }: CartCallArgs): Promise<ReadableOrderConfirmation> {
  const url = authed ? `/api/v1/auth/cart/${encodeURIComponent(code)}/checkout` : `/api/v1/cart/${encodeURIComponent(code)}/checkout`;
  const { data } = await api.post<ReadableOrderConfirmation>(url, payload, { params: cartStoreParams(store) });
  if (!data?.id) throw new Error("The order could not be placed. Please try again.");
  return data;
}

// GET /api/v1/cart/{code}/delivery: delivery and pickup for one store's cart, priced from the
// store's delivery settings for the PIN code (ADR 0020). A signed-in customer's cart is theirs,
// so it is read through /api/v1/auth/cart/{code}/delivery (ADR 0042).
export async function getDeliveryOptions({
  code,
  store,
  postalCode,
}: {
  code: string;
  store?: string | null;
  postalCode?: string | null;
}): Promise<ReadableDeliveryOptions> {
  const { data } = await api.get<ReadableDeliveryOptions>(`${cartBase()}/${encodeURIComponent(code)}/delivery`, {
    params: { ...cartStoreParams(store), ...(postalCode?.trim() ? { postalCode: postalCode.trim() } : {}) },
  });
  return { configured: !!data?.configured, subTotal: data?.subTotal ?? null, options: data?.options || [] };
}

// GET /api/v1/payment/methods: the payment modules the store has turned on (plan module 5.3).
export async function listPaymentMethods(store: string): Promise<PaymentMethod[]> {
  const { data } = await api.get<PaymentMethod[]>('/api/v1/payment/methods', { params: { store } });
  return Array.isArray(data) ? data : [];
}

// POST /api/v1/cart/{code}/payment/init
export async function initPayment({ code, authed = false, payload = {} }: CartCallArgs): Promise<ReadableTransaction> {
  const url = authed ? `/api/v1/auth/cart/${code}/payment/init` : `/api/v1/cart/${code}/payment/init`;
  const { data } = await api.post<ReadableTransaction>(url, payload, { params: cartStoreParams() });
  return data;
}

export interface OrderPage {
  total: number;
  /** Pages of this size in the whole (filtered) list. */
  totalPages: number;
  /** The page asked for, counted from 0. */
  page: number;
  orders: NormalizedOrder[];
}

// GET /api/v1/auth/customer/orders: the signed-in customer's orders from every store, newest
// first, each with its store (plan module 3.5). It used /auth/orders, which lists one store's.
// status (comma-separated statuses) and pharmacy (a store code) narrow the list on the server
// (customer frontend 4.4); pharmacy is not called store, because every call carries ?store=.
export async function listOrders({
  page = 0,
  count = 20,
  status,
  pharmacy,
}: { page?: number; count?: number; status?: string; pharmacy?: string } = {}): Promise<OrderPage> {
  const params: Record<string, string | number> = { page, count };
  if (status) params.status = status;
  if (pharmacy) params.pharmacy = pharmacy;
  const { data } = await api.get<ReadableOrderList>('/api/v1/auth/customer/orders', { params });
  return {
    total: data?.recordsTotal || 0,
    totalPages: data?.totalPages || 0,
    page,
    orders: (data?.orders || []).map(normalizeOrder).filter((o): o is NormalizedOrder => o !== null),
  };
}

// GET /api/v1/auth/orders/{id}. Pass the order's store (NormalizedOrder.storeCode) for an order
// placed at another store than the one being viewed.
export async function getOrder(id: number | string, storeCode?: string | null): Promise<NormalizedOrder | null> {
  const { data } = await api.get<ReadableOrder>(`/api/v1/auth/orders/${id}`, {
    params: storeCode ? { store: storeCode } : undefined,
  });
  return normalizeOrder(data);
}

/** The short list of reasons a customer can give when cancelling (decision D8); every one is optional. */
export const CANCEL_REASONS = [
  { code: "ORDERED_BY_MISTAKE", label: msg("I ordered by mistake") },
  { code: "CHANGED_MIND", label: msg("I changed my mind") },
  { code: "DELIVERY_TOO_SLOW", label: msg("It will take too long") },
  { code: "FOUND_ELSEWHERE", label: msg("I found it elsewhere") },
  { code: "OTHER", label: msg("Another reason") },
] as const;

export type CancelReason = (typeof CANCEL_REASONS)[number]["code"];

/** A note the customer may add with "Another reason", at most this long. */
export const CANCEL_NOTE_MAX = 200;

/**
 * POST /api/v1/auth/orders/{id}/cancel at the order's store (customer frontend 4.3): only the order's
 * customer, only while it is still placed. 409 when the pharmacy has moved it on; never retried.
 */
export async function cancelOrder(
  id: number | string,
  storeCode: string,
  reason?: CancelReason | null,
  note?: string,
): Promise<NormalizedOrder | null> {
  const body: { reason?: string; note?: string } = {};
  if (reason) body.reason = reason;
  const clean = (note || "").trim().slice(0, CANCEL_NOTE_MAX);
  if (reason === "OTHER" && clean) body.note = clean;
  const { data } = await api.post<ReadableOrder>(`/api/v1/auth/orders/${id}/cancel`, body, { params: { store: storeCode } });
  return normalizeOrder(data);
}

export type OrderDocumentKind = "invoice" | "credit-note";

/**
 * GET /api/v1/auth/orders/{id}/invoice or /credit-note at the order's store (customer frontend
 * Phase 4, 4.2): the PDF as issued, owner only. Returns the file and the name to save it under.
 */
export async function downloadOrderDocument(
  id: number | string,
  storeCode: string,
  kind: OrderDocumentKind,
  number: string,
): Promise<{ blob: Blob; fileName: string }> {
  const { data } = await api.get<Blob>(`/api/v1/auth/orders/${id}/${kind}`, {
    params: { store: storeCode },
    responseType: "blob",
  });
  const safe = number.replace(/[^A-Za-z0-9_-]+/g, "-").replace(/^-+|-+$/g, "") || String(id);
  return { blob: data, fileName: `${kind}-${safe}.pdf` };
}

// Signed in: GET /api/v1/auth/cart/{code}/shipping (the customer's saved address).
// Guest: POST /api/v1/cart/{code}/shipping with the delivery address (AddressLocation) as the
// body. The guest call used GET, which the backend does not serve (plan module 2.9).
export async function getShippingQuote({ code, authed = false, payload = {} }: CartCallArgs): Promise<ReadableShippingSummary> {
  if (authed) {
    const { data } = await api.get<ReadableShippingSummary>(`/api/v1/auth/cart/${code}/shipping`, {
      params: cartStoreParams(),
    });
    return data;
  }
  const { data } = await api.post<ReadableShippingSummary>(`/api/v1/cart/${code}/shipping`, payload, {
    params: cartStoreParams(),
  });
  return data;
}

export interface NormalizedOrder {
  id: number | null | undefined;
  invoice: number | null | undefined;
  status: string | null | undefined;
  total: number;
  date: string | number | null | undefined;
  items: number;
  /** The store the order was placed at. */
  pharmacy: string;
  storeCode: string | null;
  products: ReadableOrderProduct[];
  raw: ReadableOrder;
}

// ReadableOrder (v0) has no orderId, status or orderDate fields: invoice falls back to id,
// status to orderStatus and date to datePurchased, as they did before.
export function normalizeOrder(o: ReadableOrder | null | undefined): NormalizedOrder | null {
  if (!o) return null;
  return {
    id: o.id,
    invoice: o.id,
    status: o.orderStatus,
    total: o.total?.value || 0,
    date: o.datePurchased,
    items: (o.products || []).length,
    // A made-up store name was shown when the order had none (plan module 3.5).
    pharmacy: o.store?.name || o.store?.code || '',
    storeCode: o.store?.code ?? null,
    products: o.products || [],
    raw: o,
  };
}
