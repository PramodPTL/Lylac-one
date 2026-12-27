import { ORDER_STATUSES, orderSearch, orderSteps, orderStatusTone } from './order-status';

describe('order status and search', () => {
  it('has a colour for every status', () => {
    expect(ORDER_STATUSES.map(orderStatusTone)).toEqual(
      ['pending', 'pending', 'pending', 'pending', 'success', 'danger', 'danger']);
    expect(orderStatusTone('SOMETHING_NEW')).toBe('neutral');
  });

  it('puts the usual next step last and as the main button', () => {
    const look = (from: string, next: string[], delivery?: string) =>
      orderSteps(from, next, delivery).map(step => `${step.status}:${step.look}`);

    const prepared = ['OUT_FOR_DELIVERY', 'READY_FOR_PICKUP', 'CANCELED'];
    expect(look('PROCESSED', prepared, 'PICKUP'))
      .toEqual(['CANCELED:danger', 'OUT_FOR_DELIVERY:basic', 'READY_FOR_PICKUP:primary']);
    expect(look('PROCESSED', prepared, 'DELIVERY'))
      .toEqual(['CANCELED:danger', 'READY_FOR_PICKUP:basic', 'OUT_FOR_DELIVERY:primary']);
    expect(look('OUT_FOR_DELIVERY', ['DELIVERED', 'PROCESSED', 'CANCELED']))
      .toEqual(['CANCELED:danger', 'PROCESSED:basic', 'DELIVERED:primary']);
    expect(look('CANCELED', null)).toEqual([]);
  });

  it('asks before cancelled, delivered and refunded', () => {
    const asks = orderSteps('X', ['PROCESSED', 'DELIVERED', 'CANCELED', 'REFUNDED']).filter(step => step.confirm);
    expect(asks.map(step => step.status)).toEqual(['CANCELED', 'REFUNDED', 'DELIVERED']);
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
