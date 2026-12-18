import api, { tokenStore } from '@/lib/api';
import type { Address, AuthenticationResponse, PersistableCustomer, ReadableCustomer } from '@/types/api';

export interface LoginRequest {
  username: string;
  password: string;
}

// POST /api/v1/customer/login
// Response: AuthenticationResponse { id, token }
export async function login({ username, password }: LoginRequest): Promise<AuthenticationResponse> {
  const { data } = await api.post<AuthenticationResponse>('/api/v1/customer/login', { username, password });
  const token = data?.token;
  if (token) tokenStore.set(token);
  return data;
}

// POST /api/v1/customer/register
// Body: PersistableCustomer. Response: AuthenticationResponse { id, token }
export async function register(payload: PersistableCustomer): Promise<AuthenticationResponse> {
  const { data } = await api.post<AuthenticationResponse>('/api/v1/customer/register', payload);
  const token = data?.token;
  if (token) tokenStore.set(token);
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

// POST /api/v1/customer/password/reset/request
// FIXME (typed API layer check): the backend body is ResetPasswordRequest { username, returnUrl },
// so this { email } body does not match; left as is for the accounts module to fix.
export async function requestPasswordReset(email: string): Promise<unknown> {
  const { data } = await api.post<unknown>('/api/v1/customer/password/reset/request', { email });
  return data;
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
// Response: AuthenticationResponse { id, token }
export async function refreshToken(): Promise<AuthenticationResponse> {
  const { data } = await api.get<AuthenticationResponse>('/api/v1/auth/customer/refresh');
  const t = data?.token; if (t) tokenStore.set(t);
  return data;
}

// DELETE /api/v1/auth/customer/ (deletes the signed-in customer's account)
export async function deleteAccount(): Promise<void> {
  await api.delete('/api/v1/auth/customer/');
}

export function logout(): void { tokenStore.clear(); }
// TODO: Missing backend endpoint for OTP verification (SMS/phone)
// TODO: Missing backend endpoint for Google/Social login
