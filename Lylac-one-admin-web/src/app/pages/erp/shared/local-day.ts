/**
 * Dates for date inputs and API filters, as the day it is where the pharmacy is (GST fix plan G5).
 * `toISOString()` gives the day in UTC, so in India before 05:30 it gave yesterday, and the first of a
 * month at midnight became the last day of the month before.
 */
export const localDay = (d: Date = new Date()): string =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

/** The first day of the date's month, as YYYY-MM-DD in the local time zone. */
export const monthStart = (d: Date = new Date()): string => localDay(new Date(d.getFullYear(), d.getMonth(), 1));

/**
 * The first and last day of a GST return period (GST fix plan phase 7): the month of `month` (YYYY-MM), or the
 * quarter it falls in (January to March, April to June and so on).
 */
export const returnPeriod = (month: string, quarter: boolean): { from: string; to: string } => {
  const [y, m] = month.split('-').map(Number);
  const first = quarter ? Math.floor((m - 1) / 3) * 3 + 1 : m;
  const last = quarter ? first + 2 : m;
  return { from: localDay(new Date(y, first - 1, 1)), to: localDay(new Date(y, last, 0)) };
};
