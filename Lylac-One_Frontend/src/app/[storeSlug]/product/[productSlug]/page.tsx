import type { Metadata } from "next";
import { headers } from "next/headers";
import { notFound } from "next/navigation";
import { storePaths, productSegment } from "@/lib/storeSlug";
import { siteOrigin } from "@/lib/sitemap";
import { jsonLdText, nonceFromPolicy, productJsonLd } from "@/modules/product/lib/productInfo";
import { StoreProductPage } from "@/modules/store/components/StoreProductPage";
import { getStorefrontFeatures } from "@/modules/offers/services/offers.service";
import { loadStoreBySlug, loadStoreProduct, requestOrigin } from "../../storeLoader";
import { getT } from "@/i18n/server";

type ProductRouteParams = { params: Promise<{ storeSlug: string; productSlug: string }> };

// A product's own page in the store (plan module 4.3), with its name and picture in the
// page's metadata so a shared link previews properly.
export async function generateMetadata({ params }: ProductRouteParams): Promise<Metadata> {
  const t = await getT();
  const { storeSlug, productSlug } = await params;
  try {
    const store = await loadStoreBySlug(storeSlug);
    if (!store) return {};
    const product = await loadStoreProduct(store.code, productSlug);
    if (!product) return { title: t("Product not found") };
    const description = product.uses || product.composition || t("{name} from {store}.", { name: product.name, store: store.name });
    return {
      title: product.name,
      description,
      // one address per product, whichever way it was reached (storefront plan §16.2)
      alternates: { canonical: (await requestOrigin()) + storePaths.product(store.slug, productSegment(product)) },
      openGraph: {
        title: `${product.name} | ${store.name}`,
        description,
        images: product.image ? [{ url: product.image, alt: product.name }] : undefined,
        type: "website",
        siteName: "Lylac-One",
      },
    };
  } catch {
    return {};
  }
}

export default async function ProductPage({ params }: ProductRouteParams) {
  const { storeSlug, productSlug } = await params;
  // A product the store does not list answers 404, so search engines drop dead links.
  // Backend errors are not swallowed: they reach the store's error page.
  const store = await loadStoreBySlug(storeSlug);
  const product = store ? await loadStoreProduct(store.code, productSlug) : null;
  if (!store || !product) notFound();
  // schema.org Product data for search engines (customer frontend 5.5), with the nonce of the
  // page's Content Security Policy (src/proxy.ts); the JSON is escaped so it cannot end the script.
  const reviewsOn = (await getStorefrontFeatures()).reviews;
  const requestHeaders = await headers();
  const host = requestHeaders.get("x-forwarded-host") || requestHeaders.get("host") || "localhost";
  const proto = requestHeaders.get("x-forwarded-proto") || "http";
  const origin = siteOrigin(`${proto}://${host}`);
  const data = productJsonLd({
    name: product.name,
    url: origin + storePaths.product(store.slug, productSegment(product)),
    image: product.image,
    description: product.description || product.uses,
    sku: product.sku,
    brand: product.brand,
    price: product.price,
    inStock: product.inStock,
    storeName: store.name,
    // a rating only from published reviews, so none while reviews are switched off (§16.2, R6)
    rating: reviewsOn ? product.rating : undefined,
    ratingCount: reviewsOn ? product.reviews : undefined,
  });
  return (
    <>
      <script
        type="application/ld+json"
        nonce={nonceFromPolicy(requestHeaders.get("content-security-policy"))}
        dangerouslySetInnerHTML={{ __html: jsonLdText(data) }}
      />
      <StoreProductPage segment={productSlug} />
    </>
  );
}
