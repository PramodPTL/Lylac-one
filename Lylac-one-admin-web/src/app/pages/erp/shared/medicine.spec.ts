import {
  FILE_SAMPLE, medicinesOf, parseCsv, priceUnitOf, setupOfMedicine, unitsForRequest, unitsText,
} from './medicine';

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

  it('reads quoted cells with commas, quotes and line breaks', () => {
    expect(parseCsv('\uFEFFa,b\r\n"x, ""y""\nz",2\r\n\r\n,\r\n')).toEqual([['a', 'b'], ['x, "y"\nz', '2']]);
  });

  it('reads the sample it offers', () => {
    const { medicines, missing } = medicinesOf(FILE_SAMPLE);
    expect(missing).toBeFalse();
    expect(medicines.map(m => m.name)).toEqual(['Example Tablet 500', 'Example Syrup, 100 ml']);
    expect(medicines[0]).toEqual(jasmine.objectContaining({
      gstRate: 5, prescriptionRequired: false, drugSchedule: 'OTC',
      packs: [{ unitCode: 'STRIP', factor: 10 }, { unitCode: 'BOX', factor: 100 }] }));
    expect(medicines[1]).toEqual(jasmine.objectContaining({ prescriptionRequired: true, strength: null, packs: [] }));
  });

  it('takes the columns in any order, and never guesses a number it cannot read', () => {
    const { medicines } = medicinesOf('GST,Name,Strip size\nfive,A,10.5');
    expect(medicines[0]).toEqual(jasmine.objectContaining({
      name: 'A', gstRate: -1, packs: [{ unitCode: 'STRIP', factor: -1 }] }));
    expect(medicinesOf('a,b\n1,2').missing).toBeTrue();
  });
});
