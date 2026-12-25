import type { Metadata } from "next";
import { headers } from "next/headers";
import { storePaths } from "@/lib/storeSlug";
import { jsonLdText, nonceFromPolicy } from "@/modules/product/lib/productInfo";
import { pharmacyData } from "@/modules/seo/structuredData";
import { StoreHome } from "@/modules/store/components/StoreHome";
import { loadStoreBySlug, requestOrigin, type StoreRouteParams } from "./storeLoader";

// The store's canonical address is its home page's. Set in the layout it was inherited by every
// product and category page, which told search engines they were all copies of the home page.
export async function generateMetadata({ params }: StoreRouteParams): Promise<Metadata> {
  const { storeSlug } = await params;
  try {
    const canonical = (await loadStoreBySlug(storeSlug))?.configuration?.seo?.canonicalUrl;
    return canonical ? { alternates: { canonical } } : {};
  } catch {
    return {};
  }
}

// The pharmacy for search engines (storefront plan §16.2, R6): name, address, phone and logo as
// the store shows them. The page itself is drawn in the browser as before.
export default async function StoreHomePage({ params }: StoreRouteParams) {
  const { storeSlug } = await params;
  const store = await loadStoreBySlug(storeSlug).catch(() => null);
  if (!store) return <StoreHome />;
  const data = pharmacyData({
    name: store.name || store.code,
    url: (await requestOrigin()) + storePaths.home(store.slug || storeSlug),
    phone: store.phone,
    logo: store.logoUrl,
    address: store.address,
  });
  const nonce = nonceFromPolicy((await headers()).get("content-security-policy"));
  return (
    <>
      <script type="application/ld+json" nonce={nonce} dangerouslySetInnerHTML={{ __html: jsonLdText(data) }} />
      <StoreHome />
    </>
  );
}
