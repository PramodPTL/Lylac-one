import { ParamMap } from '@angular/router';

/** Rows a page the lists offer (ADR 0050). */
export const PAGE_SIZES = [10, 20, 50, 100];

export type SortDirection = 'asc' | 'desc';

/**
 * Where a list stands, as kept in the address: `page` (from 1), `size`, `sort` and `dir`. The
 * filters of each list sit beside them under their own names.
 */
export interface ListQuery {
  page: number;
  size: number;
  /** A sort key the list's API knows, or null for the API's own order. */
  sort: string | null;
  direction: SortDirection | null;
}

export interface ListDefaults {
  size?: number;
  /** The page sizes the screen offers, when not the usual ones; any other `size` in the address is ignored. */
  sizes?: number[];
  /** The sort keys the screen offers; any other `sort` in the address is ignored. */
  sorts?: string[];
}

/** Reads a list's place from the address, falling back to the first page of the default size. */
export const readListQuery = (params: ParamMap, defaults: ListDefaults = {}): ListQuery => {
  const size = Number(params.get('size'));
  const page = Number(params.get('page'));
  const sort = params.get('sort');
  const dir = params.get('dir');
  return {
    page: Number.isInteger(page) && page > 0 ? page : 1,
    size: (defaults.sizes ?? PAGE_SIZES).includes(size) ? size : (defaults.size ?? 20),
    sort: sort && (!defaults.sorts || defaults.sorts.includes(sort)) ? sort : null,
    direction: dir === 'asc' || dir === 'desc' ? dir : null,
  };
};

/**
 * The API parameters of a list's place: `page` counted from 0, `count`, and the sort when one is
 * chosen. ERP and store lists both read these names.
 */
export const listParams = (query: ListQuery): Record<string, string> => {
  const params: Record<string, string> = {
    page: String(Math.max(0, query.page - 1)),
    count: String(query.size),
  };
  if (query.sort) {
    params.sort = query.sort;
    params.direction = query.direction || 'asc';
  }
  return params;
};

/**
 * The address change for a list: a change of filter, sort or size goes back to page 1, and an
 * empty value leaves the address. `page` given in `change` wins.
 */
export const listChange = (change: Record<string, any>): Record<string, any> =>
  Object.fromEntries(Object.entries({ page: null, ...change })
    .map(([key, value]) => [key, value === '' || value == null ? null : value]));

/** The address change after a click on a sortable column: the same column flips, another starts ascending. */
export const sortChange = (current: ListQuery, key: string): Record<string, any> => {
  const direction: SortDirection = current.sort === key && current.direction !== 'desc' ? 'desc' : 'asc';
  return listChange({ sort: key, dir: direction });
};

/**
 * When a filter leaves fewer pages than the page in the address, the last page that exists. Null
 * when the page is fine.
 */
export const pageInRange = (query: ListQuery, total: number): number | null => {
  const last = Math.max(1, Math.ceil((total || 0) / query.size));
  return query.page > last ? last : null;
};

/** The total of an ERP list from its `X-Total-Count` header; null when the API gives none. */
export const totalFrom = (header: string | null | undefined): number | null => {
  if (header == null || header === '') {
    return null;
  }
  const total = Number(header);
  return Number.isFinite(total) && total >= 0 ? total : null;
};
