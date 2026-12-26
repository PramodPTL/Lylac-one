import { ORDER_STATUSES, orderSearch, orderStatusTone } from './order-status';

describe('order status and search', () => {
  it('has a colour for every status', () => {
    expect(ORDER_STATUSES.map(orderStatusTone)).toEqual(
      ['pending', 'pending', 'pending', 'pending', 'success', 'danger', 'danger']);
    expect(orderStatusTone('SOMETHING_NEW')).toBe('neutral');
  });

  it('sends one search text as the filter that fits it', () => {
    expect(orderSearch(' 42 ')).toEqual({ id: '42' });
    expect(orderSearch('#42')).toEqual({ id: '42' });
    expect(orderSearch('+91 98123-45673')).toEqual({ phone: '9812345673' });
    expect(orderSearch('asha@mail.test')).toEqual({ email: 'asha@mail.test' });
    expect(orderSearch('asha')).toEqual({ name: 'Asha' });
    expect(orderSearch('Asha Rao')).toEqual({ name: 'Asha' });
    expect(orderSearch('ASHA')).toEqual({ name: 'ASHA' });
    expect(orderSearch('  ')).toEqual({});
  });
});
