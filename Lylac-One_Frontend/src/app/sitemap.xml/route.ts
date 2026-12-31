import { getStore } from "@/modules/store/services/store.service";
import { STORE_CODE } from "@/lib/api";
import { storePaths } from "@/lib/storeSlug";
import { siteOrigin, sitemapIndex, XML_HEADERS } from "@/lib/sitemap";
import { getStorefrontFeatures } from "@/modules/offers/services/offers.service";

export const dynamic = "force-dynamic";

// The sitemap index (plan module 7.5). The API has no public list of every store, so it
// names the configured store's sitemap; each store's own sitemap is at /<store-slug>/sitemap.xml
// and a store owner can submit it to search engines directly.
export async function GET(request: Request) {
  const paths: string[] = ["/brand-sitemap.xml"];
  try {
    const store = await getStore(STORE_CODE);
    if (store?.slug) paths.push(`${storePaths.home(store.slug)}/sitemap.xml`);
  } catch {
    // The backend is down: answer the brand pages alone rather than an error page.
  }
  // the health library's sitemap only while articles are switched on (storefront plan R5)
  if ((await getStorefrontFeatures()).articles) paths.push("/health/sitemap.xml");
  return new Response(sitemapIndex(siteOrigin(request.url), paths), { headers: XML_HEADERS });
}
