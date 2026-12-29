import { inr } from './inr.pipe';

describe('inr', () => {
  it('groups in lakhs and crores with two decimals', () => {
    expect(inr(123456)).toBe('₹1,23,456.00');
    expect(inr(12345678.5)).toBe('₹1,23,45,678.50');
    expect(inr('999.99')).toBe('₹999.99');
    expect(inr(-1500)).toBe('-₹1,500.00');
  });

  it('shows nothing for no amount, and zero without a sign', () => {
    expect([inr(null), inr(undefined), inr('')]).toEqual(['', '', '']);
    expect(inr(-0)).toBe('₹0.00');
  });
});
