import api from '@/lib/api';
import { cartStoreParams } from '@/modules/cart/services/cart.service';
import type {
  ReadableOrder,
  ReadableOrderConfirmation,
  ReadableOrderList,
  ReadableOrderProduct,
  ReadableShippingSummary,
  ReadableTransaction,
} from '@/types/api';

export interface CartCallArgs<P = Record<string, unknown>> {
  code: string;
  authed?: boolean;
  payload?: P;
}

// POST /api/v1/cart/{code}/checkout (guest) or /api/v1/auth/cart/{code}/checkout (authed)
export async function checkoutCart({ code, authed = false, payload = {} }: CartCallArgs): Promise<ReadableOrderConfirmation> {
  const url = authed ? `/api/v1/auth/cart/${code}/checkout` : `/api/v1/cart/${code}/checkout`;
  const { data } = await api.post<ReadableOrderConfirmation>(url, payload, { params: cartStoreParams() });
  return data;
}

// POST /api/v1/cart/{code}/payment/init
export async function initPayment({ code, authed = false, payload = {} }: CartCallArgs): Promise<ReadableTransaction> {
  const url = authed ? `/api/v1/auth/cart/${code}/payment/init` : `/api/v1/cart/${code}/payment/init`;
  const { data } = await api.post<ReadableTransaction>(url, payload, { params: cartStoreParams() });
  return data;
}

export interface OrderPage {
  total: number;
  orders: NormalizedOrder[];
}

// GET /api/v1/auth/orders
export async function listOrders({ page = 0, count = 20 }: { page?: number; count?: number } = {}): Promise<OrderPage> {
  const { data } = await api.get<ReadableOrderList>('/api/v1/auth/orders', { params: { page, count } });
  return {
    total: data?.recordsTotal || 0,
    orders: (data?.orders || []).map(normalizeOrder).filter((o): o is NormalizedOrder => o !== null),
  };
}

// GET /api/v1/auth/orders/{id}
export async function getOrder(id: number | string): Promise<NormalizedOrder | null> {
  const { data } = await api.get<ReadableOrder>(`/api/v1/auth/orders/${id}`);
  return normalizeOrder(data);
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
  pharmacy: string;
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
    pharmacy: o.store?.name || 'Rajaram Medical store',
    products: o.products || [],
    raw: o,
  };
}
