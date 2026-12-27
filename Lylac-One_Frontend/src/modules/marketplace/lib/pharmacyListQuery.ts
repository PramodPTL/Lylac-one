// The nearby pharmacies screen kept in the address (ADR 0050): /?view=all-pharmacies&q=&sort=name,
// so a reload and a shared link keep the search and the order.

export type PharmacySort = "distance" | "name";

export interface PharmacyListQuery {
  q: string;
  sort: PharmacySort;
}

type Param = string | null | undefined;

export function parsePharmacyListQuery(get: (key: string) => Param): PharmacyListQuery {
  return { q: (get("q") || "").trim().slice(0, 100), sort: get("sort") === "name" ? "name" : "distance" };
}

/** The address of the screen; the defaults stay out of it. */
export function pharmacyListHref(query: PharmacyListQuery): string {
  const params = new URLSearchParams({ view: "all-pharmacies" });
  if (query.q.trim()) params.set("q", query.q.trim());
  if (query.sort === "name") params.set("sort", "name");
  return `/?${params.toString()}`;
}
