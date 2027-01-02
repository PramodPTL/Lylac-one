import { emptySetup, factorOf, onlineUnit, UnitSetup } from './unit-setup/unit-setup';
import { unitLabel } from './pack-units';

/** A pack of a medicine in the shared list, in base units. */
export interface MedicinePack {
  unitCode: string;
  factor: number;
  sellable?: boolean;
}

/** A medicine of Lylac-One's shared list, as the API sends it (docs/v2/medicine-list-plan.md). */
export interface Medicine {
  id?: number;
  name: string;
  genericName?: string;
  brand?: string;
  strength?: string;
  dosageForm?: string;
  manufacturer?: string;
  hsnCode?: string;
  drugSchedule?: string;
  composition?: string;
  prescriptionRequired?: boolean;
  gtin?: string;
  status?: 'ACTIVE' | 'RETIRED';
  baseUnit?: string;
  contentQuantity?: number;
  contentUnit?: string;
  gstRate?: number;
  taxClassId?: number;
  packs?: MedicinePack[];
  /** It has a base unit and a GST rate or class, so a pharmacy can add it as it is. */
  complete?: boolean;
  /** The product of the signed-in branch that is linked to it. */
  productId?: number;
}

/** What a medicine is counted and sold in: "TABLET, STRIP (10 tablets), BOX (100 tablets)". */
export const unitsText = (m: Medicine): string => !m.baseUnit ? ''
  : [m.baseUnit, ...(m.packs ?? []).map(p => unitLabel(p.unitCode, p.factor, m.baseUnit))].join(', ');

/** The unit form for a medicine: its packs, each given in base units. */
export const setupOfMedicine = (m: Medicine | null): UnitSetup => !m?.baseUnit ? emptySetup() : {
  baseUnit: m.baseUnit, contentQuantity: m.contentQuantity ?? null, contentUnit: m.contentUnit ?? '',
  looseSaleAllowed: false,
  packs: (m.packs ?? []).map(p =>
    ({ unitCode: p.unitCode, holds: p.factor, of: m.baseUnit, sellable: p.sellable !== false })),
};

/** The unit a pharmacy's shop price is for (ADR 0051), such as STRIP (10 tablets). */
export const priceUnitOf = (m: Medicine): string => {
  const unit = onlineUnit(setupOfMedicine(m));
  return unitLabel(unit.code, unit.factor, m.baseUnit);
};

/** The units as the API takes them. */
export const unitsForRequest = (setup: UnitSetup): Partial<Medicine> => {
  const content = +setup.contentQuantity > 0 && setup.contentUnit;
  return {
    baseUnit: setup.baseUnit, contentQuantity: content ? +setup.contentQuantity : null,
    contentUnit: content ? setup.contentUnit : null,
    packs: setup.packs.map(p => ({ unitCode: p.unitCode, factor: factorOf(setup, p.unitCode), sellable: p.sellable })),
  };
};

/** The columns of a medicine file, in the order of the sample. */
export const FILE_COLUMNS = ['name', 'strength', 'manufacturer', 'generic_name', 'brand', 'dosage_form', 'composition',
  'hsn', 'schedule', 'prescription', 'gst', 'base_unit', 'strip_size', 'box_size', 'barcode'];

export const FILE_SAMPLE = [FILE_COLUMNS.join(','),
  'Example Tablet 500,500 mg,Example Pharma,Paracetamol,Example,Tablet,Paracetamol 500 mg,30049099,OTC,no,5,TABLET,10,'
    + '100,',
  '"Example Syrup, 100 ml",,Example Pharma,,Example,Syrup,,30049099,H,yes,5,BOTTLE,,,'].join('\r\n') + '\r\n';

/** Rows of a CSV text; a cell in quotes may hold commas, quotes ("") and line breaks. */
export const parseCsv = (text: string): string[][] => {
  const rows: string[][] = [];
  let row: string[] = [];
  let cell = '';
  let quoted = false;
  const s = (text ?? '').replace(/^\uFEFF/, '');
  const endRow = () => {
    row.push(cell.trim());
    cell = '';
    if (row.some(c => c)) {
      rows.push(row);
    }
    row = [];
  };
  for (let i = 0; i < s.length; i++) {
    const ch = s[i];
    if (quoted) {
      if (ch !== '"') {
        cell += ch;
      } else if (s[i + 1] === '"') {
        cell += '"';
        i++;
      } else {
        quoted = false;
      }
    } else if (ch === '"' && !cell.trim()) {
      cell = '';
      quoted = true;
    } else if (ch === ',') {
      row.push(cell.trim());
      cell = '';
    } else if (ch === '\n' || ch === '\r') {
      if (ch === '\r' && s[i + 1] === '\n') {
        i++;
      }
      endRow();
    } else {
      cell += ch;
    }
  }
  endRow();
  return rows;
};

const YES = ['yes', 'y', 'true', '1'];

/**
 * The medicines of a file, whose first row names its columns in any order. A number that cannot be read is sent as
 * it is not: the line keeps an impossible value, so the API refuses it with its reason instead of guessing.
 */
export const medicinesOf = (text: string): { medicines: Medicine[]; missing: boolean } => {
  const [header, ...rows] = parseCsv(text);
  const names = (header ?? []).map(h => h.toLowerCase().replace(/[\s-]+/g, '_'));
  if (!names.includes('name')) {
    return { medicines: [], missing: true };
  }
  const medicines = rows.map(row => {
    const at = (column: string) => row[names.indexOf(column)] || null;
    const amount = (column: string) => at(column) === null ? null : Number.isFinite(+at(column)) ? +at(column) : -1;
    const packs: MedicinePack[] = [['STRIP', 'strip_size'], ['BOX', 'box_size']]
      .filter(([, column]) => at(column) !== null)
      .map(([unitCode, column]) => ({ unitCode, factor: Number.isInteger(amount(column)) ? amount(column) : -1 }));
    return {
      name: at('name'), strength: at('strength'), manufacturer: at('manufacturer'), genericName: at('generic_name'),
      brand: at('brand'), dosageForm: at('dosage_form'), composition: at('composition'), hsnCode: at('hsn'),
      drugSchedule: at('schedule'), prescriptionRequired: YES.includes((at('prescription') ?? '').toLowerCase()),
      gstRate: amount('gst'), baseUnit: at('base_unit'), gtin: at('barcode'), packs,
    } as Medicine;
  });
  return { medicines, missing: false };
};
