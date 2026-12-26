import { listCategories, listProducts } from "@/modules/medicine/services/medicine.service";
import { productSegment, storePaths } from "@/lib/storeSlug";
import { MAX_SITEMAP_PRODUCTS, siteOrigin, urlset, XML_HEADERS, type SitemapEntry } from "@/lib/sitemap";
import { loadStoreBySlug } from "../storeLoader";
import { getStorefrontFeatures, listStoreOffers } from "@/modules/offers/services/offers.service";

export const dynamic = "force-dynamic";

const PAGE_SIZE = 100;

// One store's sitemap (plan module 7.5): its home page, categories and product pages.
export async function GET(request: Request, { params }: { params: Promise<{ storeSlug: string }> }) {
  const { storeSlug } = await params;
  try {
    return await storeSitemap(request, storeSlug);
  } catch {
    // The backend could not be reached: ask search engines to come back later.
    return new Response("Sitemap unavailable", { status: 503, headers: { "Retry-After": "3600" } });
  }
}

async function storeSitemap(request: Request, storeSlug: string): Promise<Response> {
  const store = await loadStoreBySlug(storeSlug);
  if (!store) return new Response("Not found", { status: 404 });

  const slug = store.slug;
  const entries: SitemapEntry[] = [
    { path: storePaths.home(slug), changeFrequency: "daily", priority: 1 },
    // The store information page (customer frontend 6.8).
    { path: storePaths.about(slug), changeFrequency: "monthly", priority: 0.5 },
  ];
  // the offers page while offers are on and the store has some (storefront plan §16.2, R6); its
  // reviews are on the information page above; library articles live at /health, not here
  if ((await getStorefrontFeatures()).offers && (await listStoreOffers(store.code).catch(() => [])).length > 0) {
    entries.push({ path: storePaths.offers(slug), changeFrequency: "weekly", priority: 0.4 });
  }

  const categories = await listCategories(store.code);
  for (const category of categories) {
    for (const id of [category.id, ...category.children.map((child) => child.id)]) {
      if (id != null) entries.push({ path: storePaths.category(slug, id), changeFrequency: "weekly", priority: 0.6 });
    }
  }

  for (let page = 0, products = 0; products < MAX_SITEMAP_PRODUCTS; page += 1) {
    const result = await listProducts({ store: store.code, page, count: PAGE_SIZE });
    for (const product of result.products) {
      entries.push({ path: storePaths.product(slug, productSegment(product)), changeFrequency: "weekly", priority: 0.8 });
    }
    products += result.products.length;
    if (result.products.length < PAGE_SIZE || page + 1 >= result.totalPages) break;
  }

  return new Response(urlset(siteOrigin(request.url), entries), { headers: XML_HEADERS });
}
