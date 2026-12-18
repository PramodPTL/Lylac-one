import { afterEach, describe, expect, it, vi } from 'vitest';
import type { AxiosAdapter } from 'axios';
import type { AxiosRequestConfig } from 'axios';
import api, { cookieSessionStore, sessionStore, tokenStore } from './api';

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

describe('cookie session (ADR 0024)', () => {
  afterEach(() => {
    vi.unstubAllEnvs();
    window.localStorage.clear();
  });

  // Answers 200 and keeps the request, so a test can look at what was sent.
  function capture() {
    const seen: AxiosRequestConfig[] = [];
    const adapter: AxiosAdapter = (config) => {
      seen.push(config);
      return Promise.resolve({ data: {}, status: 200, statusText: 'OK', headers: {}, config });
    };
    return { seen, adapter };
  }

  it('sends the cookie, the CSRF token and no bearer token', async () => {
    vi.stubEnv('NEXT_PUBLIC_SESSION_COOKIE', 'true');
    tokenStore.set('header.payload.sig');
    cookieSessionStore.set({ csrf: 'csrf-1', expires: Date.now() + 60_000 });
    const { seen, adapter } = capture();

    await api.patch('/api/v1/auth/customer/', {}, { adapter });

    expect(seen[0].withCredentials).toBe(true);
    expect(seen[0].headers?.['X-CSRF-Token']).toBe('csrf-1');
    expect(seen[0].headers?.['X-Session']).toBe('cookie');
    expect(seen[0].headers?.Authorization).toBeUndefined();
  });

  it('keeps the CSRF token and the end time from a sign-in, never a token', () => {
    vi.stubEnv('NEXT_PUBLIC_SESSION_COOKIE', 'true');
    sessionStore.save({ id: 1, token: null, csrfToken: 'csrf-2', expires: 123 });
    expect(sessionStore.current()).toBe('csrf-2');
    expect(sessionStore.expires()).toBe(123);
    expect(tokenStore.get()).toBeNull();
  });

  it('ends the session on a 401 to a call that carried the CSRF token', async () => {
    vi.stubEnv('NEXT_PUBLIC_SESSION_COOKIE', 'true');
    cookieSessionStore.set({ csrf: 'csrf-3', expires: Date.now() + 60_000 });
    const { seen, stop } = watchUnauthorized();

    await expect(api.get('/api/v1/auth/customer/profile', { adapter: unauthorized })).rejects.toMatchObject({ status: 401 });

    expect(seen).toHaveBeenCalledTimes(1);
    expect(sessionStore.current()).toBeNull();
    stop();
  });

  it('leaves bearer clients as they were when the setting is off', async () => {
    tokenStore.set('header.payload.sig');
    const { seen, adapter } = capture();

    await api.get('/api/v1/auth/customer/profile', { adapter });

    expect(seen[0].headers?.Authorization).toBe('Bearer header.payload.sig');
    expect(seen[0].headers?.['X-Session']).toBeUndefined();
    expect(seen[0].withCredentials).toBeFalsy();
  });
});
