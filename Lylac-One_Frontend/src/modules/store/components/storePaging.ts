// Reads ?page=N as a page number from 1, falling back to 1 for anything else.
export function pageFromParam(value: string | string[] | null | undefined): number {
  const raw = Array.isArray(value) ? value[0] : value;
  const page = Number.parseInt(raw || "", 10);
  return Number.isFinite(page) && page > 0 ? page : 1;
}
