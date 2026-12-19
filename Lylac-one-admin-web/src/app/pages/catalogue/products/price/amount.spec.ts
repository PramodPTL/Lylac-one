import { amountOf } from './amount';

describe('amountOf', () => {
  it('keeps every digit whatever the currency prefix', () => {
    expect(amountOf('₹1,234.00')).toBe('1234.00');
    expect(amountOf('INR1,23,456.50')).toBe('123456.50');
    expect(amountOf('Rs.99.50')).toBe('99.50');
    expect(amountOf('$5.00')).toBe('5.00');
    expect(amountOf('250.00')).toBe('250.00');
    expect(amountOf(undefined)).toBe('');
  });
});
