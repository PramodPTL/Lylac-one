import { afterEach, describe, expect, it, vi } from 'vitest';
import api from '@/lib/api';
import { downloadOrderDocument, getOrder, getShippingQuote, listOrders } from './order.service';

afterEach(() => vi.restoreAllMocks());

describe('getShippingQuote (plan module 2.9)', () => {
  it('posts the delivery address for a guest cart', async () => {
    const post = vi.spyOn(api, 'post').mockResolvedValue({ data: { quote: true } });
    const get = vi.spyOn(api, 'get');
    const address = { postalCode: '560034', country: 'IN' };
    await getShippingQuote({ code: 'cart1', payload: address });
    expect(get).not.toHaveBeenCalled();
    expect(post.mock.calls[0][0]).toBe('/api/v1/cart/cart1/shipping');
    expect(post.mock.calls[0][1]).toEqual(address);
  });

  it('reads the quote for a signed-in cart', async () => {
    const get = vi.spyOn(api, 'get').mockResolvedValue({ data: { quote: true } });
    const post = vi.spyOn(api, 'post');
    await getShippingQuote({ code: 'cart1', authed: true });
    expect(post).not.toHaveBeenCalled();
    expect(get.mock.calls[0][0]).toBe('/api/v1/auth/cart/cart1/shipping');
  });
});

describe('order history across stores (plan module 3.5)', () => {
  it('lists orders from every store with each order\'s pharmacy', async () => {
    const get = vi.spyOn(api, 'get').mockResolvedValue({
      data: {
        recordsTotal: 2,
        orders: [
          { id: 7, orderStatus: 'ORDERED', total: { value: 120 }, store: { code: 'STOREB', name: 'Green Cross' }, products: [{}] },
          { id: 3, orderStatus: 'DELIVERED', total: { value: 40 }, store: { code: 'DEFAULT', name: 'City Pharmacy' } },
        ],
      },
    });
    const page = await listOrders({ count: 25 });
    expect(get.mock.calls[0][0]).toBe('/api/v1/auth/customer/orders');
    expect(get.mock.calls[0][1]).toEqual({ params: { page: 0, count: 25 } });
    expect(page.total).toBe(2);
    expect(page.orders.map((o) => [o.id, o.pharmacy, o.storeCode, o.items])).toEqual([
      [7, 'Green Cross', 'STOREB', 1],
      [3, 'City Pharmacy', 'DEFAULT', 0],
    ]);
  });

  it('sends the status and pharmacy filters only when set (Phase 4, 4.4)', async () => {
    const get = vi.spyOn(api, 'get').mockResolvedValue({ data: { orders: [], recordsTotal: 45, totalPages: 3 } });
    const page = await listOrders({ page: 2, count: 20, status: 'CANCELED,REFUNDED', pharmacy: 'GL' });
    expect(get.mock.calls[0][1]).toEqual({ params: { page: 2, count: 20, status: 'CANCELED,REFUNDED', pharmacy: 'GL' } });
    expect(page.totalPages).toBe(3);
    expect(page.page).toBe(2);
  });

  it('shows no made-up pharmacy when the order has no store', async () => {
    vi.spyOn(api, 'get').mockResolvedValue({ data: { orders: [{ id: 1 }] } });
    const page = await listOrders();
    expect(page.orders[0].pharmacy).toBe('');
  });

  it('reads an order at the store it was placed at', async () => {
    const get = vi.spyOn(api, 'get').mockResolvedValue({ data: { id: 7 } });
    await getOrder(7, 'STOREB');
    expect(get.mock.calls[0][1]).toEqual({ params: { store: 'STOREB' } });
  });
});

describe('order documents (Phase 4, 4.2)', () => {
  it('downloads a document of the order at its own store as a file', async () => {
    const blob = new Blob(['%PDF']);
    const get = vi.spyOn(api, 'get').mockResolvedValue({ data: blob });
    const file = await downloadOrderDocument(7, 'CITYCARE', 'credit-note', 'CN/2026-27/../1');
    expect(get).toHaveBeenCalledWith('/api/v1/auth/orders/7/credit-note', { params: { store: 'CITYCARE' }, responseType: 'blob' });
    expect(file).toEqual({ blob, fileName: 'credit-note-CN-2026-27-1.pdf' });
    get.mockRestore();
  });
});

describe('customer cancel (Phase 4, 4.3)', () => {
  it('posts the optional reason, and a note only with another reason, to the order store', async () => {
    const { cancelOrder } = await import('./order.service');
    const post = vi.spyOn(api, 'post').mockResolvedValue({ data: { id: 7, orderStatus: 'CANCELED' } });
    await cancelOrder(7, 'CITYCARE', 'OTHER', '  bought it nearby  ');
    await cancelOrder(7, 'CITYCARE', 'CHANGED_MIND', 'ignored');
    await cancelOrder(7, 'CITYCARE', null, '');
    expect(post.mock.calls[0]).toEqual(['/api/v1/auth/orders/7/cancel', { reason: 'OTHER', note: 'bought it nearby' }, { params: { store: 'CITYCARE' } }]);
    expect(post.mock.calls[1][1]).toEqual({ reason: 'CHANGED_MIND' });
    expect(post.mock.calls[2][1]).toEqual({});
    post.mockRestore();
  });
});
