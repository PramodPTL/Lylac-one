import type { Metadata } from "next";
import { storePaths } from "@/lib/storeSlug";
import { StoreCategoriesPage } from "@/modules/store/components/StoreCategoriesPage";
import { loadStoreBySlug, requestOrigin, type StoreRouteParams } from "../storeLoader";

// All of a store's categories (storefront plan §8.4, "View all" on the home page).
export async function generateMetadata({ params }: StoreRouteParams): Promise<Metadata> {
  const { storeSlug } = await params;
  try {
    const store = await loadStoreBySlug(storeSlug);
    if (!store) return {};
    return {
      title: `All categories | ${store.name}`,
      description: `Browse every category of medicines and health products at ${store.name}.`,
      alternates: { canonical: (await requestOrigin()) + storePaths.categories(store.slug) },
    };
  } catch {
    return {};
  }
}

export default function CategoriesPage() {
  return <StoreCategoriesPage />;
}
