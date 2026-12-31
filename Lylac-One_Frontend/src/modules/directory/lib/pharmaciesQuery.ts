import { SEARCH_MAX, type AddressParams } from "./medicinesQuery";

/** What /pharmacies shows, kept in its address: /pharmacies/jodhpur?q=care&page=2. */
export type PharmaciesQuery = { q: string; page: number };

const first = (value: string | string[] | undefined) => (Array.isArray(value) ? value[0] : value) ?? "";

export function parsePharmaciesQuery(params: AddressParams): PharmaciesQuery {
  const page = Number.parseInt(first(params.page), 10);
  return { q: first(params.q).trim().slice(0, SEARCH_MAX), page: Number.isFinite(page) && page > 0 ? page : 1 };
}

/** A city's part of the address: "Sri Ganganagar" is sri-ganganagar. Letters of every script stay. */
export const citySlug = (city: string) => city.normalize("NFC").toLowerCase().replace(/[^\p{L}\p{M}\p{N}]+/gu, "-").replace(/^-|-$/g, "");

/** The city an address names, or null when no listed pharmacy is there. */
export function cityFromSlug<T extends { name: string }>(cities: T[], segment: string): T | null {
  let slug: string;
  try {
    slug = decodeURIComponent(segment).normalize("NFC").toLowerCase();
  } catch {
    return null;
  }
  return cities.find((city) => citySlug(city.name) === slug) ?? null;
}

export function pharmaciesHref(city: string | null, { q = "", page = 1 }: Partial<PharmaciesQuery> = {}): string {
  const params = new URLSearchParams();
  if (q) params.set("q", q);
  if (page > 1) params.set("page", String(page));
  const query = params.toString();
  return `/pharmacies${city ? `/${encodeURIComponent(citySlug(city))}` : ""}${query ? `?${query}` : ""}`;
}
