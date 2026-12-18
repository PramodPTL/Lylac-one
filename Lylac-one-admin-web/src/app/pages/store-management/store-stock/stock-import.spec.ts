import { countLines, skippedGroups, toCountedAt, toThreshold } from './stock-import';

describe('stock import helpers', () => {
  it('turns a local date and time into an ISO time with the browser offset', () => {
    const value = toCountedAt('2026-12-18T09:30');
    expect(value).toMatch(/^2026-12-18T09:30:00[+-]\d{2}:\d{2}$/);
    const back = new Date(value);
    expect(back.getFullYear()).toBe(2026);
    expect(back.getHours()).toBe(9);
    expect(back.getMinutes()).toBe(30);
  });

  it('keeps a blank time blank and refuses one it cannot read', () => {
    expect(toCountedAt('')).toBe('');
    expect(toCountedAt(null)).toBe('');
    expect(toCountedAt('18/12/2026 09:30')).toBeNull();
    expect(toCountedAt('2026-02-30T10:00')).toBeNull();
  });

  it('counts lines without the header and blank lines', () => {
    expect(countLines('sku,quantity\nA1,4\n\nB2,0\r\n')).toBe(2);
    expect(countLines('A1,4\nB2,0')).toBe(2);
    expect(countLines('\uFEFFName,Qty,"SKU"\n"Paracetamol, 500 mg",7,PARA-500')).toBe(1);
    expect(countLines('')).toBe(0);
  });

  it('reads the low-stock level as a whole number or nothing', () => {
    expect(toThreshold('')).toBeNull();
    expect(toThreshold(null)).toBeNull();
    expect(toThreshold('5')).toBe(5);
    expect(toThreshold(' 0 ')).toBe(0);
    expect(toThreshold('-1')).toBeUndefined();
    expect(toThreshold('2.5')).toBeUndefined();
    expect(toThreshold('1000001')).toBeUndefined();
  });

  it('lists only the groups of SKUs that were skipped', () => {
    expect(skippedGroups({ received: 3, updated: 1, notFound: ['X'], invalid: ['line 3'] }))
      .toEqual([{ key: 'NOT_FOUND', skus: ['X'] }, { key: 'INVALID', skus: ['line 3'] }]);
    expect(skippedGroups(null)).toEqual([]);
  });
});
