import type { SitemapEntry } from "@/lib/sitemap";
import { BRAND_PAGES } from "./brandPaths";

/** Pages that search engines may list; an account page is private. */
export function brandSitemapEntries(pages: Record<string, { path: string; ready: boolean }> = BRAND_PAGES): SitemapEntry[] {
  return [
    { path: "/", changeFrequency: "daily", priority: 1 },
    ...Object.values(pages)
      .filter((page) => page.ready && page.path !== BRAND_PAGES.account.path)
      .map((page): SitemapEntry => ({ path: page.path, changeFrequency: "monthly", priority: page.path.startsWith("/legal/") ? 0.3 : 0.7 })),
  ];
}
