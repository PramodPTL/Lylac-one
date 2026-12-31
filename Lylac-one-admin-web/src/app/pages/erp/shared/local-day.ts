/**
 * Dates for date inputs and API filters, as the day it is where the pharmacy is (GST fix plan G5).
 * `toISOString()` gives the day in UTC, so in India before 05:30 it gave yesterday, and the first of a
 * month at midnight became the last day of the month before.
 */
export const localDay = (d: Date = new Date()): string =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

/** The first day of the date's month, as YYYY-MM-DD in the local time zone. */
export const monthStart = (d: Date = new Date()): string => localDay(new Date(d.getFullYear(), d.getMonth(), 1));
