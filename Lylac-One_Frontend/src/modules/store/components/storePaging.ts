// Reads ?page=N as a page number from 1, falling back to 1 for anything else.
export function pageFromParam(value: string | string[] | null | undefined): number {
  const raw = Array.isArray(value) ? value[0] : value;
  const page = Number.parseInt(raw || "", 10);
  return Number.isFinite(page) && page > 0 ? page : 1;
}

// Reads ?brand=N as a brand id; anything else means every brand.
export function brandFromParam(value: string | string[] | null | undefined): string {
  const raw = Array.isArray(value) ? value[0] : value;
  return raw && /^\d+$/.test(raw) ? raw : "";
}
