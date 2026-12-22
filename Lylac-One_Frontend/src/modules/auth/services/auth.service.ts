import api, { sessionStore, tokenStore, usesCookieSession } from '@/lib/api';
import type { Address, AuthenticationResponse, PersistableCustomer, ReadableCustomer } from '@/types/api';

export interface LoginRequest {
  username: string;
  password: string;
}

// POST /api/v1/customer/login
// Response: AuthenticationResponse { id, token }, or { id, csrfToken, expires } in a cookie session
export async function login({ username, password }: LoginRequest): Promise<AuthenticationResponse> {
  const { data } = await api.post<AuthenticationResponse>('/api/v1/customer/login', { username, password });
  sessionStore.save(data);
  return data;
}

// POST /api/v1/customer/register
// Body: PersistableCustomer. Response: AuthenticationResponse { id, token }
export async function register(payload: PersistableCustomer): Promise<AuthenticationResponse> {
  const { data } = await api.post<AuthenticationResponse>('/api/v1/customer/register', payload);
  sessionStore.save(data);
  return data;
}

// GET /api/v1/auth/customer/profile
export async function getProfile(): Promise<ReadableCustomer> {
  const { data } = await api.get<ReadableCustomer>('/api/v1/auth/customer/profile');
  return data;
}

// PATCH /api/v1/auth/customer/
export async function updateProfile(payload: PersistableCustomer): Promise<unknown> {
  const { data } = await api.patch<unknown>('/api/v1/auth/customer/', payload);
  return data;
}

// PATCH /api/v1/auth/customer/address
export async function updateAddress(payload: PersistableCustomer | Address): Promise<unknown> {
  const { data } = await api.patch<unknown>('/api/v1/auth/customer/address', payload);
  return data;
}

// POST /api/v1/customer/password/reset/request, body ResetPasswordRequest { username, returnUrl }.
// The backend emails a link to https://<store domain>/customer/<STORE>/reset/<token>, which
// app/customer/[store]/reset/[token] serves. returnUrl "/" adds no extra path. An unknown email
// gets the same 200 as a known one (plan module 2.5).
export async function requestPasswordReset(email: string): Promise<unknown> {
  const { data } = await api.post<unknown>('/api/v1/customer/password/reset/request', {
    username: email.trim(),
    returnUrl: '/',
  });
  return data;
}

// GET /api/v1/customer/{store}/reset/{token}: 200 while the link is valid, 400 otherwise.
export async function verifyResetToken(store: string, token: string): Promise<void> {
  await api.get(`/api/v1/customer/${encodeURIComponent(store)}/reset/${encodeURIComponent(token)}`, {
    params: { store },
  });
}

// POST /api/v1/customer/{store}/password/{token}, body { password, repeatPassword }. The link works once.
export async function setNewPassword(store: string, token: string, password: string): Promise<void> {
  await api.post(
    `/api/v1/customer/${encodeURIComponent(store)}/password/${encodeURIComponent(token)}`,
    { password, repeatPassword: password },
    { params: { store } },
  );
}

/** com.salesmanager.shop.store.security.PasswordRequest. username must be the signed-in customer. */
export interface PasswordChangeRequest {
  username: string;
  current: string;
  password: string;
  repeatPassword: string;
}

// POST /api/v1/auth/customer/password
export async function changePassword(payload: PasswordChangeRequest): Promise<unknown> {
  const { data } = await api.post<unknown>('/api/v1/auth/customer/password', payload);
  return data;
}

// GET /api/v1/auth/customer/refresh
// Response: AuthenticationResponse { id, token }, or { id, csrfToken, expires } in a cookie session
export async function refreshToken(): Promise<AuthenticationResponse> {
  const { data } = await api.get<AuthenticationResponse>('/api/v1/auth/customer/refresh');
  sessionStore.save(data);
  return data;
}

// DELETE /api/v1/auth/customer/ (deletes the signed-in customer's account)
export async function deleteAccount(): Promise<void> {
  await api.delete('/api/v1/auth/customer/');
}

// POST /api/v1/customer/logout ends the session on the backend: every token issued to the customer
// so far stops working, on every device (audit SEC-03), and a cookie session's cookie is removed
// (ADR 0024). The request carries the bearer token or the session cookie, so it is sent before the
// session is cleared here.
export async function logout(): Promise<void> {
  try {
    if (usesCookieSession() || tokenStore.get()) await api.post('/api/v1/customer/logout');
  } catch {
    // Signed out on this device either way; the backend's copy ends when the token expires.
  } finally {
    sessionStore.clear();
  }
}
// TODO: Missing backend endpoint for OTP verification (SMS/phone)
// TODO: Missing backend endpoint for Google/Social login
