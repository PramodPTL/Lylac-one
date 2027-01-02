/** A unit of a product, and how many of its smallest unit it holds. */
export interface PackUnit {
  code: string;
  factor: number;
}

/** A pack as ERP lists send it with each row (units plan, phase 3). */
export interface ApiPack {
  unitCode: string;
  factor: number;
}

/** The pack a medicine is usually counted in: its strip, else its smallest pack. A syrup may have none. */
export const usualPack = (units: PackUnit[]): PackUnit | undefined => {
  const packs = units.filter(u => u.factor > 1).sort((a, b) => a.factor - b.factor);
  return packs.find(u => u.code.toUpperCase() === 'STRIP') || packs[0];
};

/** A unit as the lists to choose from show it, with what a pack holds: "STRIP (10 tablets)", or "TABLET". */
export const unitLabel = (code: string, factor: number, baseUnit: string | null | undefined): string => {
  if (!(factor > 1)) {
    return code;
  }
  const base = (baseUnit ?? '').toLowerCase();
  return `${code} (${factor}${base && ` ${base}${base.endsWith('x') ? 'es' : 's'}`})`;
};

/** The packs of a list row as pack units. */
export const packsOf = (packs: ApiPack[] | null | undefined): PackUnit[] =>
  (packs ?? []).map(p => ({ code: p.unitCode, factor: p.factor }));

/**
 * A quantity of base units with its unit, in the usual pack and loose units: 103 with STRIP = 12 is
 * "8 STRIP + 7 TABLET (103)", 96 is "8 STRIP (96)", 7 is "7 TABLET". A quantity with no unit recorded shows the
 * number alone, so nothing is claimed that was not saved.
 */
export const formatUnits = (quantity: number, baseUnit: string | null | undefined,
  packs: ApiPack[] | null | undefined): string => {
  if (quantity === null || quantity === undefined || isNaN(+quantity)) {
    return '';
  }
  const q = +quantity;
  if (!baseUnit) {
    return `${q}`;
  }
  const pack = usualPack(packsOf(packs));
  const sign = q < 0 ? '-' : '';
  const n = Math.abs(q);
  if (!pack || n < pack.factor) {
    return `${q} ${baseUnit}`;
  }
  const whole = Math.floor(n / pack.factor);
  const loose = n % pack.factor;
  return `${sign}${whole} ${pack.code}${loose ? ` + ${loose} ${baseUnit}` : ''} (${q})`;
};

/** Adds a `<key>Units` text beside each named quantity of a list row, for the table to show. */
export const withUnits = <T extends { baseUnit?: string; packs?: ApiPack[] }>(row: T, keys: string[]): T => {
  const out: any = { ...row };
  keys.forEach(k => out[`${k}Units`] = formatUnits(out[k], row.baseUnit, row.packs));
  return out;
};

/** A page of list rows with `<key>Units` texts added, for lists the API pages. */
export const pageWithUnits = (keys: string[]) => <P extends { items: any[] }>(page: P): P =>
  ({ ...page, items: (page.items ?? []).map(r => withUnits(r, keys)) });

/**
 * Adds `<key>Shown` prices and `priceUnit` to a batch row: per base unit, or per usual pack when asked and the
 * product has one. Batches keep prices per base unit; a pack price is that times the pack size, so it can differ
 * from the printed pack price by a paisa (units plan, phase 3).
 */
export const withPrices = <T extends { baseUnit?: string; packs?: ApiPack[] }>(row: T, keys: string[],
  perPack: boolean): T => {
  const out: any = { ...row };
  const pack = perPack ? usualPack(packsOf(row.packs)) : undefined;
  const factor = pack ? pack.factor : 1;
  keys.forEach(k => out[`${k}Shown`] = out[k] === null || out[k] === undefined ? out[k] : +out[k] * factor);
  out.priceUnit = pack ? pack.code : (row.baseUnit ?? '');
  return out;
};
