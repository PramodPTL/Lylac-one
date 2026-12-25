import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { storePaths } from "@/lib/storeSlug";
import { StoreCategoryPage } from "@/modules/store/components/StoreCategoryPage";
import { parseListQuery, type ListSearchParams } from "@/modules/store/lib/listQuery";
import { assetUrl } from "@/modules/store/lib/typedLink";
import { loadStoreBySlug, loadStoreCategory, requestOrigin } from "../../storeLoader";

type CategoryRouteProps = {
  params: Promise<{ storeSlug: string; categoryId: string }>;
  searchParams: Promise<ListSearchParams>;
};

// The category's own name, description and picture (storefront plan §16.2). The canonical address
// is the category itself without filters, sorting or page, so filtered views are not indexed apart.
export async function generateMetadata({ params }: Pick<CategoryRouteProps, "params">): Promise<Metadata> {
  const { storeSlug, categoryId } = await params;
  if (!/^\d+$/.test(categoryId)) return {};
  try {
    const store = await loadStoreBySlug(storeSlug);
    if (!store) return {};
    const category = await loadStoreCategory(store.code, Number(categoryId));
    if (!category) return { title: "Category not found" };
    const name = category.description?.name || category.code || "Category";
    const description = category.description?.description || `${name} at ${store.name}.`;
    const picture = assetUrl(category.image);
    return {
      title: `${name} | ${store.name}`,
      description,
      alternates: { canonical: (await requestOrigin()) + storePaths.category(store.slug, categoryId) },
      openGraph: {
        title: `${name} | ${store.name}`,
        description,
        images: picture ? [{ url: picture, alt: name }] : undefined,
        type: "website",
        siteName: "Lylac One",
      },
    };
  } catch {
    return {};
  }
}

export default async function CategoryPage({ params, searchParams }: CategoryRouteProps) {
  const { categoryId } = await params;
  if (!/^\d+$/.test(categoryId)) notFound();
  return <StoreCategoryPage categoryId={categoryId} query={parseListQuery(await searchParams)} />;
}
