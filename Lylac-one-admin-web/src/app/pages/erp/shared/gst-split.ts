/** A tax class as `/gst/tax-classes` gives it (GST fix plan phase 2): kind of goods with its rate in force today. */
export interface TaxClassOption {
  id: number;
  code: string;
  name: string;
  current?: { rate: number; category: string } | null;
}

/** The class's rate today, or null when it has none in force. */
export const classRate = (c: TaxClassOption | null | undefined): number | null =>
  c?.current ? Number(c.current.rate) : null;

/**
 * An MRP split into taxable value and GST, as an invoice works it out: taxable = price × 100 / (100 + rate),
 * rounded to the paisa, and the GST is the rest. Null when the price or the rate is missing.
 */
export const gstSplit = (price: number, rate: number): { taxable: number; gst: number } | null => {
  if (price === null || price === undefined || rate === null || rate === undefined || isNaN(+price) || isNaN(+rate)) {
    return null;
  }
  const taxable = Math.round((+price * 100 / (100 + +rate)) * 100) / 100;
  return { taxable, gst: Math.round((+price - taxable) * 100) / 100 };
};
