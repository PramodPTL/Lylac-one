import { getStorefrontFeatures } from "@/modules/offers/services/offers.service";
import { listArticles } from "@/modules/articles/services/articles.service";
import { siteOrigin, urlset, XML_HEADERS, type SitemapEntry } from "@/lib/sitemap";

export const dynamic = "force-dynamic";

const PAGES = 20;

// The health library's sitemap (storefront plan R5): published, reviewed articles only, and an
// empty list while articles are switched off.
export async function GET(request: Request) {
  const entries: SitemapEntry[] = [];
  try {
    const features = await getStorefrontFeatures();
    if (features.articles) {
      entries.push({ path: "/health", changeFrequency: "weekly", priority: 0.6 });
      for (let page = 0; page < PAGES; page++) {
        const list = await listArticles({ page, count: 50 });
        list.articles.forEach((article) => entries.push({ path: article.canonicalPath, changeFrequency: "monthly", priority: 0.5 }));
        if (page + 1 >= list.totalPages) break;
      }
    }
  } catch {
    // The backend is down: answer what was read rather than an error page.
  }
  return new Response(urlset(siteOrigin(request.url), entries), { headers: XML_HEADERS });
}
