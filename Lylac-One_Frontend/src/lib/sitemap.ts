// Sitemaps and robots.txt for search engines (plan module 7.5). Every store lives under its
// own address (/<store-slug>, ADR 0009), so each store has its own sitemap at
// /<store-slug>/sitemap.xml, and /sitemap.xml is an index of the stores the storefront knows.

export type SitemapEntry = { path: string; changeFrequency?: "daily" | "weekly" | "monthly"; priority?: number };

/** Sitemaps may hold at most 50,000 addresses; a store's is cut well short of that. */
export const MAX_SITEMAP_PRODUCTS = 10_000;

function escapeXml(value: string): string {
  return value
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&apos;");
}

/** The site's own origin with no trailing slash, e.g. https://shop.example.in. */
export function siteOrigin(requestUrl: string, configured = process.env.NEXT_PUBLIC_SITE_URL): string {
  const value = configured?.trim() || requestUrl;
  return new URL(value).origin;
}

/** A <urlset> sitemap for paths on this site. */
export function urlset(origin: string, entries: SitemapEntry[]): string {
  const seen = new Set<string>();
  const rows = entries
    .filter((entry) => !seen.has(entry.path) && seen.add(entry.path))
    .map((entry) => {
      const parts = [`<loc>${escapeXml(origin + entry.path)}</loc>`];
      if (entry.changeFrequency) parts.push(`<changefreq>${entry.changeFrequency}</changefreq>`);
      if (entry.priority !== undefined) parts.push(`<priority>${entry.priority.toFixed(1)}</priority>`);
      return `  <url>${parts.join("")}</url>`;
    });
  return [
    '<?xml version="1.0" encoding="UTF-8"?>',
    '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">',
    ...rows,
    "</urlset>",
    "",
  ].join("\n");
}

/** A <sitemapindex> that points to other sitemaps on this site. */
export function sitemapIndex(origin: string, sitemapPaths: string[]): string {
  return [
    '<?xml version="1.0" encoding="UTF-8"?>',
    '<sitemapindex xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">',
    ...Array.from(new Set(sitemapPaths)).map((path) => `  <sitemap><loc>${escapeXml(origin + path)}</loc></sitemap>`),
    "</sitemapindex>",
    "",
  ].join("\n");
}

/** Pages that hold a visitor's own cart, order or account stay out of search results. */
export const PRIVATE_PATHS = ["/account", "/cart", "/checkout", "/customer", "/*/cart", "/*/checkout", "/*/search", "/*?view="];

export function robotsTxt(origin: string): string {
  return [
    "User-agent: *",
    "Allow: /",
    ...PRIVATE_PATHS.map((path) => `Disallow: ${path}`),
    "",
    `Sitemap: ${origin}/sitemap.xml`,
    "",
  ].join("\n");
}

export const XML_HEADERS = {
  "Content-Type": "application/xml; charset=utf-8",
  // Search engines read these rarely; an hour keeps the backend from being asked every time.
  "Cache-Control": "public, max-age=3600, s-maxage=3600",
};
