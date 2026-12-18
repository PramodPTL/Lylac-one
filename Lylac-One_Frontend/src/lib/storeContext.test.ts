import { afterEach, describe, expect, it } from 'vitest';
import { accountStore, storeForRequest, viewingStore } from './storeContext';

const ctx = { account: 'STOREB', viewing: 'STOREC', configured: 'DEFAULT' };

describe('store for each API call (plan module 2.4)', () => {
  afterEach(() => {
    window.sessionStorage.clear();
    window.localStorage.clear();
  });

  it('keeps a store the caller chose', () => {
    expect(storeForRequest('/api/v1/products', 'STOREX', ctx)).toBeUndefined();
  });

  it('sends signed-in customer calls to the account store', () => {
    expect(storeForRequest('/api/v1/auth/customer/profile', undefined, ctx)).toBe('STOREB');
    expect(storeForRequest('/api/v1/auth/orders', undefined, ctx)).toBe('STOREB');
  });

  it('sends everything else to the store being viewed', () => {
    expect(storeForRequest('/api/v1/products', undefined, ctx)).toBe('STOREC');
    expect(storeForRequest('/api/v1/customer/login', undefined, ctx)).toBe('STOREC');
    expect(storeForRequest('/api/v2/product/x', undefined, ctx)).toBe('STOREC');
  });

  it('falls back to the configured store, then to none', () => {
    expect(storeForRequest('/api/v1/products', undefined, { account: null, viewing: null, configured: 'DEFAULT' })).toBe('DEFAULT');
    expect(storeForRequest('/api/v1/auth/customer/profile', undefined, { account: null, viewing: null, configured: 'DEFAULT' })).toBe('DEFAULT');
    expect(storeForRequest('/api/v1/products', undefined, { account: null, viewing: null, configured: undefined })).toBeUndefined();
  });

  it('leaves non-API URLs alone', () => {
    expect(storeForRequest('https://cdn.example/x.png', undefined, ctx)).toBeUndefined();
    expect(storeForRequest(undefined, undefined, ctx)).toBeUndefined();
  });

  it('remembers codes in upper case', () => {
    viewingStore.set('storeb');
    accountStore.set('storec');
    expect(viewingStore.get()).toBe('STOREB');
    expect(accountStore.get()).toBe('STOREC');
    viewingStore.set(null);
    expect(viewingStore.get()).toBeNull();
  });
});
