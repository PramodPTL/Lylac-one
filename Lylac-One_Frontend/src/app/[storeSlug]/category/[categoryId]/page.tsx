import type { Metadata } from "next";
import { headers } from "next/headers";
import { notFound } from "next/navigation";
import { jsonLdText, nonceFromPolicy } from "@/modules/product/lib/productInfo";
import { breadcrumbData } from "@/modules/seo/structuredData";
import { storePaths } from "@/lib/storeSlug";
import { StoreCategoryPage } from "@/modules/store/components/StoreCategoryPage";
import { parseListQuery, type ListSearchParams } from "@/modules/store/lib/listQuery";
import { assetUrl } from "@/modules/store/lib/typedLink";
import { loadStoreBySlug, loadStoreCategory, requestOrigin } from "../../storeLoader";
import { getT } from "@/i18n/server";

type CategoryRouteProps = {
  params: Promise<{ storeSlug: string; categoryId: string }>;
  searchParams: Promise<ListSearchParams>;
};

// The category's own name, description and picture (storefront plan §16.2). The canonical address
// is the category itself without filters or sorting, so filtered views are not indexed apart; each
// page after the first is its own address (ADR 0050), so products past page 1 can be found.
export async function generateMetadata({ params, searchParams }: CategoryRouteProps): Promise<Metadata> {
  const { storeSlug, categoryId } = await params;
  const { page } = parseListQuery(await searchParams);
  if (!/^\d+$/.test(categoryId)) return {};
  const t = await getT();
  try {
    const store = await loadStoreBySlug(storeSlug);
    if (!store) return {};
    const category = await loadStoreCategory(store.code, Number(categoryId));
    if (!category) return { title: t("Category not found") };
    const name = category.description?.name || category.code || t("Category");
    const description = category.description?.description || t("{name} at {store}.", { name, store: store.name });
    const picture = assetUrl(category.image);
    return {
      // the store layout's title template adds the store's name
      title: page > 1 ? `${name} (${t("Page {page}", { page })})` : name,
      description,
      alternates: {
        canonical: (await requestOrigin()) + storePaths.category(store.slug, categoryId) + (page > 1 ? `?page=${page}` : ""),
      },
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
  const { storeSlug, categoryId } = await params;
  if (!/^\d+$/.test(categoryId)) notFound();
  const page = <StoreCategoryPage categoryId={categoryId} query={parseListQuery(await searchParams)} />;
  // the store and the category for search engines (storefront plan §16.2, R6)
  const crumbs = await categoryCrumbs(storeSlug, Number(categoryId)).catch(() => null);
  if (!crumbs) return page;
  const nonce = nonceFromPolicy((await headers()).get("content-security-policy"));
  return (
    <>
      <script type="application/ld+json" nonce={nonce} dangerouslySetInnerHTML={{ __html: jsonLdText(crumbs) }} />
      {page}
    </>
  );
}

async function categoryCrumbs(storeSlug: string, categoryId: number) {
  const store = await loadStoreBySlug(storeSlug);
  if (!store) return null;
  const category = await loadStoreCategory(store.code, categoryId);
  if (!category) return null;
  const origin = await requestOrigin();
  return breadcrumbData([
    { name: store.name || store.code, url: origin + storePaths.home(store.slug) },
    { name: category.description?.name || category.code || "Category", url: origin + storePaths.category(store.slug, categoryId) },
  ]);
}
