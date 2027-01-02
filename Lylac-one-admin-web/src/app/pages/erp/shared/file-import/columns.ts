/**
 * Which column of somebody's file holds which of our fields. Every shop's software names its columns its own way;
 * the usual names are found here, and the person corrects the rest in {@link ErpColumnMatchComponent}.
 */

/** A field that a file can fill. */
export interface FileField {
  key: string;
  required?: boolean;
}

/** The place of each field's column in the file; -1 for one the file does not have. */
export type ColumnMatch = Record<string, number>;

/** Other names a field is known by, most certain first. The field's own name always counts. */
const OTHER_NAMES = new Map<string, string[]>([
  ['name', 'product_name medicine_name item_name drug_name customer_name supplier_name party_name '
    + 'product medicine item party description item_description particulars'],
  ['manufacturer', 'manufacturer_name mfr mfg mfg_name manuf maker company company_name marketer mfg_company'],
  ['generic_name', 'generic salt_name'],
  ['dosage_form', 'form dosage'],
  ['composition', 'short_composition1 salt_composition composition1 salt content contents'],
  ['composition_2', 'short_composition2 composition2'],
  ['hsn', 'hsn_code hsn_no hsncode hsn_sac'],
  ['hsn_code', 'hsn hsn_no hsncode hsn_sac'],
  ['schedule', 'drug_schedule schedule_type sch'],
  ['drug_schedule', 'schedule schedule_type sch'],
  ['prescription', 'prescription_required rx rx_required'],
  ['prescription_required', 'prescription rx rx_required'],
  ['gst', 'gst_rate gst_percent gst_per tax_rate tax tax_percent igst igst_percent'],
  ['gst_rate', 'gst gst_percent gst_per tax_rate tax tax_percent igst igst_percent'],
  ['base_unit', 'smallest_unit'],
  ['strip_size', 'tablets_per_strip units_per_strip strip_qty'],
  ['box_size', 'tablets_per_box units_per_box'],
  ['pack_text', 'pack_size_label pack_size packing pack package'],
  ['pack_size', 'units_per_pack conversion conv'],
  ['barcode', 'ean gtin bar_code ean_code upc'],
  ['discontinued', 'is_discontinued'],
  ['sku', 'item_code product_code code product_id item_id'],
  ['price', 'selling_price sale_price sale_rate s_rate selling_rate rate mrp'],
  ['batch_no', 'batch batch_number batchno lot lot_no'],
  ['expiry_date', 'expiry exp exp_date expiry_dt'],
  ['mfg_date', 'manufacturing_date mfd mfg_dt'],
  ['quantity', 'qty stock closing_stock current_stock available_stock stock_qty balance_qty'],
  ['unit', 'uom units'],
  ['purchase_cost', 'purchase_rate purchase_price p_rate cost cost_price ptr buying_price'],
  ['selling_price', 'sale_price sale_rate s_rate selling_rate rate'],
  ['phone', 'mobile mobile_no mobile_number phone_no phone_number contact contact_no contact_number'],
  ['email', 'email_id e_mail email_address mail'],
  ['gstin', 'gst_no gst_number gstin_no gstin_number'],
  ['address', 'full_address address_1 address1'],
  ['drug_licence', 'drug_license dl_no dl_number drug_licence_no drug_license_no licence_no license_no'],
  ['payment_terms_days', 'credit_days payment_terms'],
  ['opening_balance', 'opening op_balance balance outstanding'],
  ['account_code', 'account ledger_code'],
  ['debit', 'dr'],
  ['credit', 'cr'],
].map(([field, names]) => [field, names.split(' ')]));

/** "GST %", "Gst-Rate" and "price(₹)" as gst, gst_rate and price. */
export const columnKey = (heading: string): string =>
  (heading ?? '').toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '');

/** Finds the fields a file's headings name. Fields find their own names first, and a column is used once. */
export const guessColumns = (header: string[], fields: FileField[]): ColumnMatch => {
  // without the joins, "M.R.P" is mrp and "Batch No." is batchno
  const joined = (s: string) => columnKey(s).replace(/_/g, '');
  const keys = header.map(joined);
  const match: ColumnMatch = {};
  const used = new Set<number>();
  const take = (key: string, names: string[]) => {
    for (const name of names) {
      const at = keys.findIndex((k, i) => k === joined(name) && !used.has(i));
      if (at >= 0) {
        match[key] = at;
        used.add(at);
        return;
      }
    }
  };
  fields.forEach(f => take(f.key, [f.key]));
  fields.filter(f => match[f.key] === undefined).forEach(f => take(f.key, OTHER_NAMES.get(f.key) ?? []));
  fields.forEach(f => match[f.key] ??= -1);
  return match;
};

/** Whether the match has a column for every field that needs one. */
export const isMatched = (fields: FileField[], match: ColumnMatch): boolean =>
  fields.every(f => !f.required || match[f.key] >= 0);

/** The rows with our own headings, holding only the matched columns. */
export const inOurColumns = (rows: string[][], fields: FileField[], match: ColumnMatch): string[][] => {
  const used = fields.filter(f => match[f.key] >= 0);
  return [used.map(f => f.key), ...rows.map(row => used.map(f => row[match[f.key]] ?? ''))];
};

const MEMORY = 'lylac.import-columns';
const REMEMBERED = 30;

const memory = (): Record<string, ColumnMatch> => {
  try {
    return JSON.parse(localStorage.getItem(MEMORY)) ?? {};
  } catch {
    return {};
  }
};

const signature = (kind: string, header: string[]) => `${kind}:${header.map(columnKey).join('|')}`;

/** Keeps a match in this browser, so the next file with the same headings is matched the same way. */
export const rememberColumns = (kind: string, header: string[], match: ColumnMatch) => {
  const key = signature(kind, header);
  const kept = Object.entries(memory()).filter(([k]) => k !== key).slice(1 - REMEMBERED);
  try {
    localStorage.setItem(MEMORY, JSON.stringify(Object.fromEntries([...kept, [key, match]])));
  } catch {
    // the person matches the columns again next time
  }
};

/** The match used last for these headings, else the best guess. */
export const matchFor = (kind: string, header: string[], fields: FileField[]): ColumnMatch => {
  const guess = guessColumns(header, fields);
  const kept = memory()[signature(kind, header)];
  if (!kept) {
    return guess;
  }
  const known = (at: number) => Number.isInteger(at) && at >= -1 && at < header.length;
  return Object.fromEntries(fields.map(f => [f.key, known(kept[f.key]) ? kept[f.key] : guess[f.key]]));
};
