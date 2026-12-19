import type { Metadata } from "next";
import { StoreHome } from "@/modules/store/components/StoreHome";
import { loadStoreBySlug, type StoreRouteParams } from "./storeLoader";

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

export default function StoreHomePage() {
  return <StoreHome />;
}
