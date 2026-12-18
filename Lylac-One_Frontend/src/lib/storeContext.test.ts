import { afterEach, describe, expect, it } from 'vitest';
import { storeForNewSession, storeForRequest, viewingStore } from './storeContext';

const ctx = { viewing: 'STOREC', configured: 'DEFAULT' };

describe('store for each API call (plan modules 2.4 and 3.3)', () => {
  afterEach(() => {
    window.sessionStorage.clear();
    window.localStorage.clear();
  });

  it('keeps a store the caller chose', () => {
    expect(storeForRequest('/api/v1/products', 'STOREX', ctx)).toBeUndefined();
  });

  it('sends signed-in customer calls to the store being viewed, since one account works everywhere', () => {
    expect(storeForRequest('/api/v1/auth/customer/profile', undefined, ctx)).toBe('STOREC');
    expect(storeForRequest('/api/v1/auth/orders', undefined, ctx)).toBe('STOREC');
  });

  it('sends everything else to the store being viewed', () => {
    expect(storeForRequest('/api/v1/products', undefined, ctx)).toBe('STOREC');
    expect(storeForRequest('/api/v1/customer/login', undefined, ctx)).toBe('STOREC');
    expect(storeForRequest('/api/v2/product/x', undefined, ctx)).toBe('STOREC');
  });

  it('falls back to the configured store, then to none', () => {
    expect(storeForRequest('/api/v1/products', undefined, { viewing: null, configured: 'DEFAULT' })).toBe('DEFAULT');
    expect(storeForRequest('/api/v1/auth/customer/profile', undefined, { viewing: null, configured: 'DEFAULT' })).toBe('DEFAULT');
    expect(storeForRequest('/api/v1/products', undefined, { viewing: null, configured: undefined })).toBeUndefined();
  });

  it('leaves non-API URLs alone', () => {
    expect(storeForRequest('https://cdn.example/x.png', undefined, ctx)).toBeUndefined();
    expect(storeForRequest(undefined, undefined, ctx)).toBeUndefined();
  });

  it('registers a new account at the store being viewed, else the configured one', () => {
    expect(storeForNewSession('DEFAULT')).toBe('DEFAULT');
    viewingStore.set('storeb');
    expect(storeForNewSession('DEFAULT')).toBe('STOREB');
  });

  it('remembers codes in upper case', () => {
    viewingStore.set('storeb');
    expect(viewingStore.get()).toBe('STOREB');
    viewingStore.set(null);
    expect(viewingStore.get()).toBeNull();
  });
});
