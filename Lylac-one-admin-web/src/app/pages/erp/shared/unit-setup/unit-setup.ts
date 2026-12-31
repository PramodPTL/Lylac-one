/** A product's units as one form sets them up (units plan, phase 2): base unit, packs, content and loose sale. */

/** One pack: one {@link unitCode} holds {@link holds} of {@link of}, the base unit or another pack. */
export interface PackRow {
  /** Saved packs have an id; their size cannot change. */
  id?: number;
  unitCode: string;
  holds: number;
  of: string;
  barcode?: string;
  sellable: boolean;
}

export interface UnitSetup {
  baseUnit: string;
  contentQuantity: number | null;
  contentUnit: string;
  looseSaleAllowed: boolean;
  packs: PackRow[];
}

/** A name of the fixed list (GET /catalog/unit-codes). */
export interface UnitCode {
  code: string;
  base: boolean;
  pack: boolean;
}

/** The list as the backend has it, for when it cannot be read. */
export const UNIT_CODES: UnitCode[] = [
  ['TABLET', true, false], ['CAPSULE', true, false], ['BOTTLE', true, false], ['TUBE', true, false],
  ['SACHET', true, false], ['VIAL', true, false], ['AMPOULE', true, false], ['PIECE', true, false],
  ['TIN', true, true], ['JAR', true, true], ['BOX', true, true], ['STRIP', true, true], ['CARTON', false, true],
  ['UNIT', true, false],
].map(([code, base, isPack]) => ({ code, base, pack: isPack } as UnitCode));

export const CONTENT_UNITS = ['ML', 'L', 'MG', 'G', 'KG'];

export type ProductType = 'TABLET' | 'SYRUP' | 'CREAM' | 'POWDER' | 'INJECTION' | 'OTHER';

const packRow = (unitCode: string, holds: number, of: string): PackRow =>
  ({ unitCode, holds, of, barcode: '', sellable: true });

const setupOf = (baseUnit: string, contentQuantity: number | null, contentUnit: string, packs: PackRow[]): UnitSetup =>
  ({ baseUnit, contentQuantity, contentUnit, looseSaleAllowed: false, packs });

/** The usual setup of each kind of product; every field stays editable. */
export const PRODUCT_TYPES: { type: ProductType; setup: () => UnitSetup }[] = [
  {
    type: 'TABLET',
    setup: () => setupOf('TABLET', null, '', [packRow('STRIP', 10, 'TABLET'), packRow('BOX', 10, 'STRIP')]),
  },
  { type: 'SYRUP', setup: () => setupOf('BOTTLE', 100, 'ML', []) },
  { type: 'CREAM', setup: () => setupOf('TUBE', 30, 'G', []) },
  { type: 'POWDER', setup: () => setupOf('TIN', 300, 'G', []) },
  { type: 'INJECTION', setup: () => setupOf('VIAL', 2, 'ML', [packRow('BOX', 10, 'VIAL')]) },
  { type: 'OTHER', setup: () => setupOf('PIECE', null, '', []) },
];

/** The usual setup of one kind of product. */
export const presetOf = (type: ProductType): UnitSetup => PRODUCT_TYPES.find(t => t.type === type).setup();

export const emptySetup = (): UnitSetup => presetOf('TABLET');

/** Base units in one {@code code} of the setup; NaN when a pack holds something unknown or the packs loop. */
export const factorOf = (setup: UnitSetup, code: string, seen: string[] = []): number => {
  const c = (code ?? '').toUpperCase();
  if (c === (setup.baseUnit ?? '').toUpperCase()) {
    return 1;
  }
  const row = setup.packs.find(p => (p.unitCode ?? '').toUpperCase() === c);
  if (!row || seen.includes(c) || !(row.holds >= 1) || !Number.isInteger(+row.holds)) {
    return NaN;
  }
  return +row.holds * factorOf(setup, row.of, [...seen, c]);
};

/** What is wrong with the packs, as text keys; empty when they can be saved. */
export const packProblems = (setup: UnitSetup): string[] => {
  const problems = new Set<string>();
  const codes = setup.packs.map(p => (p.unitCode ?? '').toUpperCase());
  setup.packs.forEach(p => {
    const f = factorOf(setup, p.unitCode);
    if (!p.unitCode) {
      problems.add('ERP.UNITS.PROBLEM_NAME');
    } else if (p.unitCode.toUpperCase() === (setup.baseUnit ?? '').toUpperCase()) {
      problems.add('ERP.UNITS.PROBLEM_BASE');
    } else if (codes.filter(c => c === p.unitCode.toUpperCase()).length > 1) {
      problems.add('ERP.UNITS.PROBLEM_TWICE');
    } else if (!(f >= 2)) {
      problems.add('ERP.UNITS.PROBLEM_SIZE');
    }
  });
  if ((setup.contentQuantity == null || setup.contentQuantity as any === '') !== !setup.contentUnit
    || (setup.contentQuantity != null && setup.contentQuantity as any !== '' && !(+setup.contentQuantity > 0))) {
    problems.add('ERP.UNITS.PROBLEM_CONTENT');
  }
  return [...problems];
};

/** What one online unit is (ADR 0051): the sold STRIP, else the smallest sold pack, else the base unit. */
export const onlineUnit = (setup: UnitSetup): { code: string; factor: number } => {
  const sold = setup.packs.filter(p => p.sellable).map(p => ({ code: p.unitCode, factor: factorOf(setup, p.unitCode) }))
    .filter(p => p.factor > 1);
  const strip = sold.find(p => p.code.toUpperCase() === 'STRIP');
  const smallest = sold.sort((a, b) => a.factor - b.factor)[0];
  return strip || smallest || { code: setup.baseUnit, factor: 1 };
};

/** "Bought by BOX, sold by STRIP or TABLET, online by STRIP": the largest pack, what is sold, the online unit. */
export const summary = (setup: UnitSetup): { bought: string; sold: string[]; online: string } => {
  const sized = setup.packs.map(p => ({ ...p, factor: factorOf(setup, p.unitCode) })).filter(p => p.factor > 1)
    .sort((a, b) => a.factor - b.factor);
  const sold = sized.filter(p => p.sellable).map(p => p.unitCode);
  return {
    bought: sized.length ? sized[sized.length - 1].unitCode : setup.baseUnit,
    sold: setup.looseSaleAllowed || !sold.length ? [...sold, setup.baseUnit] : sold,
    online: onlineUnit(setup).code,
  };
};

/** The packs as the API takes them: by size when they hold the base unit, else by what they hold. */
export const packsForRequest = (setup: UnitSetup) => setup.packs.map(p => {
  const holdsBase = (p.of ?? '').toUpperCase() === (setup.baseUnit ?? '').toUpperCase();
  return {
    unitCode: p.unitCode,
    ...(holdsBase ? { factor: +p.holds } : { contains: { unit: p.of, quantity: +p.holds } }),
    barcode: (p.barcode ?? '').trim() || null,
    sellable: p.sellable,
  };
});

/** A pack as the API returns it. */
export interface SavedUnit {
  id: number;
  unitCode: string;
  factor: number;
  barcode?: string;
  sellable: boolean;
}

/** Saved packs as rows: each holds a number of base units, or of the next smaller pack when that divides it. */
export const rowsFromUnits = (baseUnit: string, units: SavedUnit[]): PackRow[] => {
  const packs = units.filter(u => u.factor > 1).sort((a, b) => a.factor - b.factor);
  return packs.map((u, i) => {
    const inner = packs.slice(0, i).reverse().find(s => u.factor % s.factor === 0);
    return { id: u.id, unitCode: u.unitCode, holds: inner ? u.factor / inner.factor : u.factor,
      of: inner ? inner.unitCode : baseUnit, barcode: u.barcode ?? '', sellable: u.sellable };
  });
};
