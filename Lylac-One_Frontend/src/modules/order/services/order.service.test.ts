import { afterEach, describe, expect, it, vi } from 'vitest';
import api from '@/lib/api';
import { getShippingQuote } from './order.service';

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
