import { storeStatus } from './store-status';

describe('storeStatus', () => {
  const label = (status: string, acceptingOrders?: boolean) => storeStatus({ status, acceptingOrders }).label;

  it('follows the backend rule', () => {
    expect(label(null, true)).toBe('STORE_STATUS.LIVE');
    expect(label('active')).toBe('STORE_STATUS.LIVE');
    expect(label('ACTIVE', false)).toBe('STORE_STATUS.LIVE_CLOSED');
    expect(label('Suspended', true)).toBe('STORE_STATUS.SUSPENDED');
    expect(label('DELETED')).toBe('STORE_STATUS.DELETED');
    expect(label('PENDING')).toBe('STORE_STATUS.UNAVAILABLE');
  });
});
