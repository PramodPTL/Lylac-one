// The page numbers a numbered pager shows (ADR 0050): the first and the last page, and the pages
// around the current one, with a gap where pages are left out. Keeps the pager short on phones.

export type PagerItem = number | "gap";

export function pagerItems(page: number, totalPages: number, around = 1): PagerItem[] {
  if (totalPages <= 1) return [];
  const current = Math.min(Math.max(1, page), totalPages);
  const shown = new Set<number>([1, totalPages]);
  for (let p = current - around; p <= current + around; p++) {
    if (p >= 1 && p <= totalPages) shown.add(p);
  }
  const pages = [...shown].sort((a, b) => a - b);
  const items: PagerItem[] = [];
  pages.forEach((p, i) => {
    const previous = pages[i - 1];
    if (previous !== undefined && p - previous === 2) items.push(previous + 1);
    else if (previous !== undefined && p - previous > 2) items.push("gap");
    items.push(p);
  });
  return items;
}
