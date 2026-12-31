import type { ProductSort } from "../services/directory.service";

/** What /medicines shows, kept in its address: /medicines?q=vitamin&sort=newest&page=2. */
export type MedicinesQuery = { q: string; sort: ProductSort; page: number };
export type AddressParams = Record<string, string | string[] | undefined>;

const first = (value: string | string[] | undefined) => (Array.isArray(value) ? value[0] : value) ?? "";
/** The API refuses longer search texts. */
export const SEARCH_MAX = 100;

export function parseMedicinesQuery(params: AddressParams): MedicinesQuery {
  const page = Number.parseInt(first(params.page), 10);
  return {
    q: first(params.q).trim().slice(0, SEARCH_MAX),
    sort: first(params.sort) === "newest" ? "newest" : "name",
    page: Number.isFinite(page) && page > 0 ? page : 1,
  };
}

export function medicinesHref({ q, sort, page }: MedicinesQuery): string {
  const params = new URLSearchParams();
  if (q) params.set("q", q);
  if (sort !== "name") params.set("sort", sort);
  if (page > 1) params.set("page", String(page));
  const query = params.toString();
  return `/medicines${query ? `?${query}` : ""}`;
}
