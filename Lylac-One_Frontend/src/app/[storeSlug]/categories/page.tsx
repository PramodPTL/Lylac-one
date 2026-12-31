import type { Metadata } from "next";
import { storePaths } from "@/lib/storeSlug";
import { StoreCategoriesPage } from "@/modules/store/components/StoreCategoriesPage";
import { loadStoreBySlug, requestOrigin, type StoreRouteParams } from "../storeLoader";
import { getT } from "@/i18n/server";

// All of a store's categories (storefront plan §8.4, "View all" on the home page).
export async function generateMetadata({ params }: StoreRouteParams): Promise<Metadata> {
  const t = await getT();
  const { storeSlug } = await params;
  try {
    const store = await loadStoreBySlug(storeSlug);
    if (!store) return {};
    return {
      // the store layout's title template adds the store's name
      title: t("All categories"),
      description: t("Browse every category of medicines and health products at {name}.", { name: store.name }),
      alternates: { canonical: (await requestOrigin()) + storePaths.categories(store.slug) },
    };
  } catch {
    return {};
  }
}

export default function CategoriesPage() {
  return <StoreCategoriesPage />;
}
