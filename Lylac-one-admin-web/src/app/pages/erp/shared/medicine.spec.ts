import { priceUnitOf, setupOfMedicine, unitsForRequest, unitsText } from './medicine';

describe('medicine list', () => {
  const dolo = {
    name: 'Dolo 650', baseUnit: 'TABLET', gstRate: 5,
    packs: [{ unitCode: 'STRIP', factor: 15, sellable: true }, { unitCode: 'BOX', factor: 150, sellable: false }],
  };

  it('says in words what a medicine is counted and sold in', () => {
    expect(unitsText(dolo)).toBe('TABLET, STRIP (15 tablets), BOX (150 tablets)');
    expect(unitsText({ name: 'Old' })).toBe('');
  });

  it('prices the strip, else the smallest pack sold, else the unit itself', () => {
    expect(priceUnitOf(dolo)).toBe('STRIP (15 tablets)');
    expect(priceUnitOf({ name: 'Syrup', baseUnit: 'BOTTLE', packs: [] })).toBe('BOTTLE');
  });

  it('keeps the packs through the unit form', () => {
    expect(unitsForRequest(setupOfMedicine(dolo))).toEqual({
      baseUnit: 'TABLET', contentQuantity: null, contentUnit: null, packs: dolo.packs });
  });

  it('works out a box of strips in tablets', () => {
    const setup = setupOfMedicine(null);
    expect(unitsForRequest(setup).packs).toEqual([{ unitCode: 'STRIP', factor: 10, sellable: true },
      { unitCode: 'BOX', factor: 100, sellable: true }]);
  });
});
