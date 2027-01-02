import { ColumnMatch, FileField } from './file-import/columns';
import { Medicine, MedicinePack } from './medicine';

/** What a medicine file can hold, in the order of the sample. */
export const MEDICINE_FIELDS: FileField[] = [
  { key: 'name', required: true },
  ...['strength', 'manufacturer', 'generic_name', 'brand', 'dosage_form', 'composition', 'composition_2', 'hsn',
    'schedule', 'prescription', 'gst', 'base_unit', 'strip_size', 'box_size', 'pack_text', 'barcode', 'discontinued']
    .map(key => ({ key })),
];

/** Two columns only other people's files have are not in our sample. */
const SAMPLE_COLUMNS = MEDICINE_FIELDS.map(f => f.key)
  .filter(k => !['composition_2', 'pack_text', 'discontinued'].includes(k));

export const FILE_SAMPLE = [SAMPLE_COLUMNS.join(','),
  'Example Tablet 500,500 mg,Example Pharma,Paracetamol,Example,Tablet,Paracetamol 500 mg,30049099,OTC,no,5,TABLET,10,'
    + '100,',
  '"Example Syrup, 100 ml",,Example Pharma,,Example,Syrup,,30049099,H,yes,5,BOTTLE,,,'].join('\r\n') + '\r\n';

/** What a row gets when it does not say it itself. */
export interface MedicineDefaults {
  gst: number | null;
  hsn: string;
  prescription: boolean;
}

/** A medicine and its row in the file, counted from the header. */
export interface FileMedicine {
  row: number;
  medicine: Medicine;
}

export interface MedicineFile {
  medicines: FileMedicine[];
  /** Rows left out because their own column says the medicine is not made any more. */
  discontinued: number;
  /** Rows that repeat an earlier row: the same name, strength and maker. */
  repeated: number;
}

const YES = ['yes', 'y', 'true', '1', 'rx', 'required'];
const NO = ['no', 'n', 'false', '0', 'not required'];

const CONTAINERS = ['BOTTLE', 'TUBE', 'SACHET', 'VIAL', 'AMPOULE', 'TIN', 'JAR', 'BOX', 'STRIP'];
const CONTENTS: [RegExp, string][] = [
  [/^ml\b/i, 'ML'], [/^(l|ltr|litre|liter)s?\b/i, 'L'], [/^mg\b/i, 'MG'], [/^(g|gm|gms|gram|grams)\b/i, 'G'],
  [/^kgs?\b/i, 'KG'],
];

/**
 * The units that words such as "strip of 10 tablets", "bottle of 100 ml Syrup" or "vial of 1 Injection" mean.
 * Anything else gives none, so a wrong pack is never guessed; the medicine then waits for somebody to fill it in.
 */
export const unitsOfText = (text: string | null): Partial<Medicine> => {
  const m = /^\s*(\w+)\s+of\s+(\d+(?:\.\d+)?)\s*(.*)$/i.exec(text ?? '');
  const container = m?.[1].toUpperCase();
  if (!m || !CONTAINERS.includes(container)) {
    return {};
  }
  const count = +m[2];
  const inside = m[3];
  const piece = /\b(tablet|tab)s?\b/i.test(inside) ? 'TABLET' : /\b(capsule|cap)s?\b/i.test(inside) ? 'CAPSULE' : null;
  if (container === 'STRIP' || container === 'BOX') {
    return !piece || !Number.isInteger(count) ? {}
      : { baseUnit: piece, packs: count < 2 ? [] : [{ unitCode: container, factor: count }] };
  }
  const content = CONTENTS.find(([words]) => words.test(inside))?.[1];
  // a bottle of 30 tablets is sold whole, and so is a vial of 1 injection
  return content && count > 0 ? { baseUnit: container, contentQuantity: count, contentUnit: content, packs: [] }
    : piece || count === 1 ? { baseUnit: container, packs: [] } : {};
};

/**
 * The medicines of a file's rows. A number that cannot be read is sent as it is not: the row keeps an impossible
 * value, so the API refuses it with its reason instead of guessing.
 */
export const medicinesOf = (rows: string[][], match: ColumnMatch, defaults: MedicineDefaults): MedicineFile => {
  const out: MedicineFile = { medicines: [], discontinued: 0, repeated: 0 };
  const seen = new Set<string>();
  rows.forEach((row, i) => {
    const at = (key: string) => (match[key] >= 0 && row[match[key]]) || null;
    const says = (key: string) => (at(key) ?? '').toLowerCase();
    const amount = (key: string) => {
      const v = at(key)?.replace(/%$/, '').trim();
      return v === undefined ? null : v !== '' && Number.isFinite(+v) ? +v : -1;
    };
    if (YES.includes(says('discontinued')) || says('discontinued') === 'discontinued') {
      out.discontinued++;
      return;
    }
    const same = ['name', 'strength', 'manufacturer'].map(k => says(k).replace(/\s+/g, ' ')).join('\n');
    if (at('name') && seen.has(same)) {
      out.repeated++;
      return;
    }
    seen.add(same);
    const packs: MedicinePack[] = [['STRIP', 'strip_size'], ['BOX', 'box_size']]
      .filter(([, column]) => at(column) !== null)
      .map(([unitCode, column]) => ({ unitCode, factor: Number.isInteger(amount(column)) ? amount(column) : -1 }));
    const units = at('base_unit') || packs.length ? { baseUnit: at('base_unit'), packs }
      : { baseUnit: null, packs, ...unitsOfText(at('pack_text')) };
    out.medicines.push({
      row: i + 2,
      medicine: {
        name: at('name'), strength: at('strength'), manufacturer: at('manufacturer'), genericName: at('generic_name'),
        brand: at('brand'), dosageForm: at('dosage_form'),
        composition: [at('composition'), at('composition_2')].filter(Boolean).join(' + ') || null,
        hsnCode: at('hsn') ?? (defaults.hsn.trim() || null),
        drugSchedule: at('schedule')?.replace(/^sch(edule|\.)?[\s-]*/i, '') || null,
        prescriptionRequired: YES.includes(says('prescription'))
          || (!NO.includes(says('prescription')) && defaults.prescription),
        gstRate: amount('gst') ?? defaults.gst, gtin: at('barcode'), ...units,
      } as Medicine,
    });
  });
  return out;
};

/** A medicine that no pharmacy can add yet, because its base unit or GST is not known. */
export const isIncomplete = (m: Medicine): boolean => !m.baseUnit || m.gstRate === null || m.gstRate === undefined;
