import { afterEach, describe, expect, it, vi } from 'vitest';
import type { AxiosAdapter } from 'axios';
import api, { tokenStore } from './api';

// Answers every call with a 401, like the backend does for a bad token or a wrong password.
const unauthorized: AxiosAdapter = (config) =>
  Promise.reject({ config, response: { status: 401, data: { message: 'Unauthorized' } } });

function watchUnauthorized() {
  const seen = vi.fn();
  window.addEventListener('lylac:unauthorized', seen);
  return { seen, stop: () => window.removeEventListener('lylac:unauthorized', seen) };
}

describe('401 handling (plan module 2.1)', () => {
  afterEach(() => window.localStorage.clear());

  it('ends the session when a signed-in call is refused', async () => {
    tokenStore.set('header.payload.sig');
    const { seen, stop } = watchUnauthorized();
    await expect(api.get('/api/v1/auth/customer/profile', { adapter: unauthorized })).rejects.toMatchObject({ status: 401 });
    expect(seen).toHaveBeenCalledTimes(1);
    expect(tokenStore.get()).toBeNull();
    stop();
  });

  it('treats a 401 from sign-in as a wrong password, not an ended session', async () => {
    tokenStore.set('header.payload.sig');
    const { seen, stop } = watchUnauthorized();
    await expect(api.post('/api/v1/customer/login', {}, { adapter: unauthorized })).rejects.toMatchObject({ status: 401 });
    expect(seen).not.toHaveBeenCalled();
    expect(tokenStore.get()).toBe('header.payload.sig');
    stop();
  });

  it('ignores a 401 on a call that carried no token', async () => {
    const { seen, stop } = watchUnauthorized();
    await expect(api.get('/api/v1/products', { adapter: unauthorized })).rejects.toMatchObject({ status: 401 });
    expect(seen).not.toHaveBeenCalled();
    stop();
  });
});
