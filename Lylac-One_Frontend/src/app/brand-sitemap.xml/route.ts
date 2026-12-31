import { siteOrigin, urlset, XML_HEADERS } from "@/lib/sitemap";
import { brandSitemapEntries } from "@/modules/brand/lib/brandSitemap";

export const dynamic = "force-dynamic";

// Lylac-One's own pages for search engines (brand site plan, module 2.5).
export function GET(request: Request) {
  return new Response(urlset(siteOrigin(request.url), brandSitemapEntries()), { headers: XML_HEADERS });
}
