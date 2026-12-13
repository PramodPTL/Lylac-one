import { cache } from "react";
import { notFound } from "next/navigation";
import { STORE_DETAILS } from "@/lib/constants/mockData";
import { storeApi } from "@/services";
import { StoreStorefront } from "@/modules/store/components/StoreStorefront";

// Store pages are rendered per request from the store in the URL, so branding
// and catalog edits show up without a rebuild and any store code works.
export const dynamic = "force-dynamic";

type StoreRouteParams = { params: Promise<{ slug: string }> };

// The URL segment is the store code, lower-cased (ADR 0006 moves this to
// MerchantStore.storeSlug). Deduplicated between generateMetadata and the page.
const loadStore = cache(async (slug: string) => {
  const code = decodeURIComponent(slug || "").trim().toUpperCase();
  if (!code) return null;
  return storeApi.getStore(code);
});

export async function generateMetadata({ params }: StoreRouteParams) {
  const { slug } = await params;
  let store;
  try {
    store = await loadStore(slug);
  } catch {
    // The page itself reports the error; keep metadata generic.
    return { title: "Lylac One" };
  }
  if (!store) return { title: "Store not found | Lylac One" };
  const details = STORE_DETAILS[store.id];
  const seo = store.configuration?.seo;
  const description =
    seo?.metaDescription ||
    details?.description ||
    `Order genuine medicines from ${store.name} delivered fast.`;
  const title = seo?.metaTitle || `${store.name} | Lylac One`;
  return {
    title,
    description,
    keywords: seo?.metaKeywords,
    alternates: seo?.canonicalUrl ? { canonical: seo.canonicalUrl } : undefined,
    openGraph: {
      title: seo?.ogTitle || title,
      description: seo?.ogDescription || description,
      images: [
        {
          url: seo?.ogImage || store.image,
          width: 940,
          height: 650,
          alt: store.name,
        },
      ],
      type: "website",
      siteName: "Lylac One",
    },
    twitter: {
      card: "summary_large_image",
      title,
      description,
      images: [store.image],
    },
  };
}

export default async function StorePage({ params }: StoreRouteParams) {
  const { slug } = await params;
  // Unknown store -> 404 page. Backend/network errors are not swallowed: they
  // reach error.tsx instead of being shown as "store not found".
  const store = await loadStore(slug);
  if (!store) notFound();
  return <StoreStorefront store={store} isLive />;
}
