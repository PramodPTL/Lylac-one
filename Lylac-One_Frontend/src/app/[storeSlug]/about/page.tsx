import type { Metadata } from "next";
import { StoreAboutPage } from "@/modules/store/components/StoreAboutPage";
import { loadStoreBySlug, type StoreRouteParams } from "../storeLoader";

// A pharmacy's information page (customer frontend 6.8): indexable, titled from the store. An
// unknown slug is answered by the store layout's not-found page.
export async function generateMetadata({ params }: StoreRouteParams): Promise<Metadata> {
  const { storeSlug } = await params;
  try {
    const store = await loadStoreBySlug(storeSlug);
    if (!store) return {};
    return {
      title: `About ${store.name}`,
      description: store.description || `Contact details, opening hours and licences of ${store.name}.`,
    };
  } catch {
    return {};
  }
}

export default function AboutPage() {
  return <StoreAboutPage />;
}
