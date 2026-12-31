import {
  factorOf, onlineUnit, packProblems, packsForRequest, presetOf, rowsFromUnits, summary, UnitSetup,
} from './unit-setup';

/** The unit form's arithmetic (units plan, phase 2): a box given in strips, the online unit and the summary line. */
describe('unit setup', () => {
  const tablet = (): UnitSetup => presetOf('TABLET');

  it('works a box of 10 strips of 12 out as 120 tablets', () => {
    const s = tablet();
    s.packs[0].holds = 12;
    expect(factorOf(s, 'STRIP')).toBe(12);
    expect(factorOf(s, 'BOX')).toBe(120);
    expect(factorOf(s, 'TABLET')).toBe(1);
    expect(packsForRequest(s)).toEqual([
      { unitCode: 'STRIP', factor: 12, barcode: null, sellable: true },
      { unitCode: 'BOX', contains: { unit: 'STRIP', quantity: 10 }, barcode: null, sellable: true },
    ]);
  });

  it('names what is wrong: no size, a base unit pack, a pack twice, packs holding each other, half a content', () => {
    expect(packProblems(tablet())).toEqual([]);
    const s = tablet();
    s.packs[0].holds = 1;
    expect(packProblems(s)).toContain('ERP.UNITS.PROBLEM_SIZE');
    const loop = tablet();
    loop.packs[0].of = 'BOX';
    expect(packProblems(loop)).toContain('ERP.UNITS.PROBLEM_SIZE');
    const twice = tablet();
    twice.packs[1].unitCode = 'STRIP';
    expect(packProblems(twice)).toContain('ERP.UNITS.PROBLEM_TWICE');
    const base = tablet();
    base.packs[0].unitCode = 'TABLET';
    expect(packProblems(base)).toContain('ERP.UNITS.PROBLEM_BASE');
    const content = presetOf('SYRUP');
    content.contentUnit = '';
    expect(packProblems(content)).toEqual(['ERP.UNITS.PROBLEM_CONTENT']);
  });

  it('sells online by the strip, else the smallest sold pack, else the base unit', () => {
    const s = tablet();
    expect(onlineUnit(s)).toEqual({ code: 'STRIP', factor: 10 });
    s.packs[0].sellable = false;
    expect(onlineUnit(s)).toEqual({ code: 'BOX', factor: 100 });
    expect(onlineUnit(presetOf('SYRUP'))).toEqual({ code: 'BOTTLE', factor: 1 });
  });

  it('sums the setup up: bought by the largest pack, sold by what is sold, the base unit only with loose sale', () => {
    const s = tablet();
    expect(summary(s)).toEqual({ bought: 'BOX', sold: ['STRIP', 'BOX'], online: 'STRIP' });
    s.looseSaleAllowed = true;
    s.packs[1].sellable = false;
    expect(summary(s)).toEqual({ bought: 'BOX', sold: ['STRIP', 'TABLET'], online: 'STRIP' });
    expect(summary(presetOf('POWDER'))).toEqual({ bought: 'TIN', sold: ['TIN'], online: 'TIN' });
  });

  it('shows saved packs as the next smaller pack they hold, and leaves out the base unit\'s own barcode row', () => {
    const rows = rowsFromUnits('TABLET', [
      { id: 1, unitCode: 'TABLET', factor: 1, sellable: true },
      { id: 3, unitCode: 'BOX', factor: 120, sellable: true },
      { id: 2, unitCode: 'STRIP', factor: 12, sellable: false, barcode: '890' },
      { id: 4, unitCode: 'CARTON', factor: 1300, sellable: false },
    ]);
    expect(rows.map(r => [r.id, r.unitCode, r.holds, r.of, r.sellable])).toEqual([
      [2, 'STRIP', 12, 'TABLET', false], [3, 'BOX', 10, 'STRIP', true], [4, 'CARTON', 1300, 'TABLET', false]]);
  });
});
