import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { StoreProductPage } from "@/modules/store/components/StoreProductPage";
import { loadStoreBySlug, loadStoreProduct } from "../../storeLoader";

type ProductRouteParams = { params: Promise<{ storeSlug: string; productSlug: string }> };

// A product's own page in the store (plan module 4.3), with its name and picture in the
// page's metadata so a shared link previews properly.
export async function generateMetadata({ params }: ProductRouteParams): Promise<Metadata> {
  const { storeSlug, productSlug } = await params;
  try {
    const store = await loadStoreBySlug(storeSlug);
    if (!store) return {};
    const product = await loadStoreProduct(store.code, productSlug);
    if (!product) return { title: "Product not found" };
    const description = product.uses || product.composition || `${product.name} from ${store.name}.`;
    return {
      title: product.name,
      description,
      openGraph: {
        title: `${product.name} | ${store.name}`,
        description,
        images: product.image ? [{ url: product.image, alt: product.name }] : undefined,
        type: "website",
        siteName: "Lylac One",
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
  if (!store || !(await loadStoreProduct(store.code, productSlug))) notFound();
  return <StoreProductPage segment={productSlug} />;
}
