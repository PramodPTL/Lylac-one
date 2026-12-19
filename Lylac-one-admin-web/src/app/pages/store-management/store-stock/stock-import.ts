/** Same limits as the API (StockImportFacade, ADR 0022). */
export const MAX_LINES = 5000;
export const MAX_THRESHOLD = 1000000;

export interface StockImportResult {
  countedAt?: string;
  received?: number;
  updated?: number;
  olderThanLastCount?: string[];
  notFound?: string[];
  noStockRow?: string[];
  invalid?: string[];
}

export interface StockSettings {
  lowStockThreshold?: number | null;
  keySet?: boolean;
  keyCreated?: string | null;
}

const pad = (n: number) => String(Math.abs(Math.trunc(n))).padStart(2, '0');

/**
 * Turns a datetime-local value ("2026-12-18T09:30") into the ISO date-time with offset that
 * the API takes ("2026-12-18T09:30:00+05:30"), using the browser's own time zone.
 * Blank stays blank, which the API reads as now. Returns null for a value it can't read.
 */
export function toCountedAt(local: string | null | undefined): string | null {
  const value = (local || '').trim();
  if (!value) {
    return '';
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?$/.exec(value);
  if (!match) {
    return null;
  }
  const [, y, mo, d, h, mi, s] = match;
  const date = new Date(Number(y), Number(mo) - 1, Number(d), Number(h), Number(mi), Number(s || 0));
  if (isNaN(date.getTime()) || date.getMonth() !== Number(mo) - 1 || date.getDate() !== Number(d)) {
    return null;
  }
  const offset = -date.getTimezoneOffset();
  const sign = offset >= 0 ? '+' : '-';
  return `${y}-${mo}-${d}T${h}:${mi}:${s || '00'}${sign}${pad(offset / 60)}:${pad(offset % 60)}`;
}

/**
 * Lines that carry something, without a header line, counted as the API does (StockCsv): a first
 * line with a column named sku is a header. Used for the size check and the count shown.
 */
export function countLines(csv: string | null | undefined): number {
  const text = (csv || '').replace(/^\uFEFF/, '');
  const lines = text.split(/\r\n|\n|\r/).filter(l => l.trim().length > 0);
  if (lines.length > 0 && lines[0].split(',').some(cell => cell.trim().replace(/^"|"$/g, '').toLowerCase() === 'sku')) {
    return lines.length - 1;
  }
  return lines.length;
}

/** The low-stock level as the API takes it: a whole number from 0, or null to clear it. */
export function toThreshold(value: unknown): number | null | undefined {
  if (value === null || value === undefined || String(value).trim() === '') {
    return null;
  }
  const text = String(value).trim();
  if (!/^\d+$/.test(text)) {
    return undefined;
  }
  const n = Number(text);
  return n > MAX_THRESHOLD ? undefined : n;
}

/** The groups of SKUs that were not applied, in the order the page shows them, empty ones left out. */
export function skippedGroups(result: StockImportResult | null | undefined): { key: string; skus: string[] }[] {
  if (!result) {
    return [];
  }
  return [
    { key: 'NOT_FOUND', skus: result.notFound || [] },
    { key: 'NO_STOCK_ROW', skus: result.noStockRow || [] },
    { key: 'OLDER', skus: result.olderThanLastCount || [] },
    { key: 'INVALID', skus: result.invalid || [] },
  ].filter(g => g.skus.length > 0);
}
