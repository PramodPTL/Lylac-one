import { Tone } from '../ui/status-badge/status-badge.component';

export interface StoreStatus {
  /** Translation key. */
  label: string;
  tone: Tone;
}

/** How the platform treats a store: the same rule as StoreAvailability in the backend. */
export const storeStatus = (profile?: { status?: string; acceptingOrders?: boolean } | null): StoreStatus => {
  const status = (profile?.status || '').trim().toUpperCase();
  if (status === 'SUSPENDED' || status === 'DELETED') {
    return { label: `STORE_STATUS.${status}`, tone: 'danger' };
  }
  if (status && status !== 'ACTIVE') {
    return { label: 'STORE_STATUS.UNAVAILABLE', tone: 'pending' };
  }
  return profile?.acceptingOrders === false
    ? { label: 'STORE_STATUS.LIVE_CLOSED', tone: 'pending' }
    : { label: 'STORE_STATUS.LIVE', tone: 'success' };
};
