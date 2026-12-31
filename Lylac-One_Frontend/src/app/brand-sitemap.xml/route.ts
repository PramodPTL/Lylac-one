import { siteOrigin, urlset, XML_HEADERS } from "@/lib/sitemap";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { brandSitemapEntries } from "@/modules/brand/lib/brandSitemap";
import { listCities } from "@/modules/directory/services/directory.service";

export const dynamic = "force-dynamic";

// Lylac-One's own pages for search engines (brand site plan, modules 2.5 and 8.1). Without an answer
// from the API the city pages are left out, and the rest stays.
export async function GET(request: Request) {
  const cities = await listCities().catch(() => []);
  const entries = brandSitemapEntries(BRAND_PAGES, cities.map((city) => city.name));
  return new Response(urlset(siteOrigin(request.url), entries), { headers: XML_HEADERS });
}
