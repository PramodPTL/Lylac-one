// The brand select moved into FilterBar (customer frontend Phase 1, 1.2), which owns the list's
// address through ../lib/listQuery. listHref stays for links that carry only a brand and a page.

/** A list's address with its brand and page. */
export function listHref(base: string, brand: string, page = 1): string {
  const [path, query] = base.split("?");
  const params = new URLSearchParams(query);
  if (brand) params.set("brand", brand);
  if (page > 1) params.set("page", String(page));
  const text = params.toString();
  return text ? `${path}?${text}` : path;
}
