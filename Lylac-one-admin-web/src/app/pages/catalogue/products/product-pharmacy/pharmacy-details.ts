/** Same limits as the API (PharmacyProductService, ADR 0021). */
export const COMPOSITION_MAX = 2000;
export const HSN_PATTERN = /^(\d{4}|\d{6}|\d{8})$/;
export const GST_PATTERN = /^\d{1,3}(\.\d{1,2})?$/;

export interface PharmacyDetails {
  productId?: number;
  saved?: boolean;
  prescriptionRequired?: boolean;
  drugSchedule?: string | null;
  composition?: string | null;
  hsnCode?: string | null;
  gstRate?: number | string | null;
  /** For a pharmacy on the ERP: the product's tax class (GST fix plan phase 2). */
  taxClassId?: number | null;
  taxClassName?: string | null;
}

export interface PharmacyForm {
  prescriptionRequired: boolean;
  drugSchedule: string;
  composition: string;
  hsnCode: string;
  gstRate: string;
  taxClassId: number | null;
}

const text = (value: unknown): string => (value === null || value === undefined ? '' : String(value).trim());

/** The form's starting values from what the API read. */
export function toPharmacyForm(details: PharmacyDetails | null | undefined): PharmacyForm {
  const d = details || {};
  return {
    prescriptionRequired: !!d.prescriptionRequired,
    drugSchedule: text(d.drugSchedule),
    composition: text(d.composition),
    hsnCode: text(d.hsnCode),
    gstRate: text(d.gstRate),
    taxClassId: d.taxClassId ?? null,
  };
}

/** True when the GST rate is empty or a percentage from 0 to 40 with at most two decimals (no GST rate is higher). */
export function validGstRate(value: unknown): boolean {
  const v = text(value);
  return v === '' || (GST_PATTERN.test(v) && Number(v) <= 40);
}

/** True when the HSN code is empty or 4, 6 or 8 digits (spaces ignored). */
export function validHsnCode(value: unknown): boolean {
  const v = text(value).replace(/\s+/g, '');
  return v === '' || HSN_PATTERN.test(v);
}

/** The body for PUT /private/product/{id}/pharmacy. Empty fields are sent as null, which clears them. */
export function toPharmacyBody(form: Partial<PharmacyForm>) {
  const schedule = text(form.drugSchedule);
  const composition = text(form.composition);
  const hsn = text(form.hsnCode).replace(/\s+/g, '');
  const gst = text(form.gstRate);
  return {
    prescriptionRequired: !!form.prescriptionRequired,
    drugSchedule: schedule === '' ? null : schedule.toUpperCase(),
    composition: composition === '' ? null : composition,
    hsnCode: hsn === '' ? null : hsn,
    gstRate: gst === '' ? null : Number(gst),
    taxClassId: form.taxClassId ?? null,
  };
}
