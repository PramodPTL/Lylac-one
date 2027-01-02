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
