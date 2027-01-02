import { formatUnits, pageWithUnits, unitLabel, usualPack, withPrices, withUnits } from './pack-units';

describe('pack units', () => {
  const strip = [{ unitCode: 'STRIP', factor: 12 }, { unitCode: 'BOX', factor: 120 }];

  it('shows a quantity as usual packs and loose units, with the base units it stands for', () => {
    expect(formatUnits(103, 'TABLET', strip)).toBe('8 STRIP + 7 TABLET (103)');
    expect(formatUnits(96, 'TABLET', strip)).toBe('8 STRIP (96)');
    expect(formatUnits(7, 'TABLET', strip)).toBe('7 TABLET');
    expect(formatUnits(-15, 'TABLET', strip)).toBe('-1 STRIP + 3 TABLET (-15)');
    expect(formatUnits(0, 'TABLET', strip)).toBe('0 TABLET');
  });

  it('shows a syrup in bottles, and claims no unit that was not saved', () => {
    expect(formatUnits(5, 'BOTTLE', [])).toBe('5 BOTTLE');
    expect(formatUnits(5, null, strip)).toBe('5');
    expect(formatUnits(null, 'TABLET', strip)).toBe('');
  });

  it('says what a pack holds in words, and a single unit by its name alone', () => {
    expect(unitLabel('STRIP', 10, 'TABLET')).toBe('STRIP (10 tablets)');
    expect(unitLabel('BOX', 100, 'TABLET')).toBe('BOX (100 tablets)');
    expect(unitLabel('CARTON', 12, 'BOX')).toBe('CARTON (12 boxes)');
    expect(unitLabel('TABLET', 1, 'TABLET')).toBe('TABLET');
    expect(unitLabel('STRIP', 10, null)).toBe('STRIP (10)');
  });

  it('counts in the strip before a smaller pack, else in the smallest pack', () => {
    expect(usualPack([{ code: 'BOX', factor: 100 }, { code: 'STRIP', factor: 10 }, { code: 'TIN', factor: 5 }]))
      .toEqual({ code: 'STRIP', factor: 10 });
    expect(usualPack([{ code: 'BOX', factor: 100 }, { code: 'CARTON', factor: 50 }]))
      .toEqual({ code: 'CARTON', factor: 50 });
    expect(usualPack([{ code: 'TABLET', factor: 1 }])).toBeUndefined();
  });

  it('adds texts beside the quantities of each row of a page', () => {
    const row = { onHand: 103, reserved: 0, baseUnit: 'TABLET', packs: strip };
    expect(withUnits(row, ['onHand']))
      .toEqual(jasmine.objectContaining({ onHand: 103, onHandUnits: '8 STRIP + 7 TABLET (103)' }));
    expect((pageWithUnits(['reserved'])({ items: [row] }).items[0] as any).reservedUnits).toBe('0 TABLET');
  });

  it('shows batch prices per base unit, or per usual pack on request', () => {
    const batch = {
      mrp: 2.2666, sellingPrice: 2, purchaseCost: null, baseUnit: 'TABLET', packs: [{ unitCode: 'STRIP', factor: 15 }],
    };
    expect(withPrices(batch, ['mrp', 'sellingPrice', 'purchaseCost'], false))
      .toEqual(jasmine.objectContaining({
        mrpShown: 2.2666, sellingPriceShown: 2, purchaseCostShown: null, priceUnit: 'TABLET',
      }));
    const perStrip: any = withPrices(batch, ['mrp', 'sellingPrice'], true);
    expect([perStrip.mrpShown.toFixed(2), perStrip.sellingPriceShown, perStrip.priceUnit])
      .toEqual(['34.00', 30, 'STRIP']);
    expect((withPrices({ mrp: 50, baseUnit: 'BOTTLE', packs: [] }, ['mrp'], true) as any).priceUnit).toBe('BOTTLE');
  });
});
