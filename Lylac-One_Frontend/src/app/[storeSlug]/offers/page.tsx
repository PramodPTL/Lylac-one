import type { Metadata } from "next";
import { StoreOffersPage } from "@/modules/offers/components/StoreOffersPage";
import { loadStoreBySlug, type StoreRouteParams } from "../storeLoader";
import { getT } from "@/i18n/server";

// A pharmacy's live offer codes with their full terms (storefront plan R3, §8.8). The page shows
// nothing to buy while offers are switched off, and nothing links to it then.
export async function generateMetadata({ params }: StoreRouteParams): Promise<Metadata> {
  const t = await getT();
  const { storeSlug } = await params;
  try {
    const store = await loadStoreBySlug(storeSlug);
    if (!store) return {};
    return { title: t("Offers at {name}", { name: store.name }), robots: { index: false } };
  } catch {
    return {};
  }
}

export default function OffersPage() {
  return <StoreOffersPage />;
}
