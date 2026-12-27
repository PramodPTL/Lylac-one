import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { StoreShell } from "@/modules/store/components/StoreShell";
import { loadStoreBySlug, type StoreRouteParams } from "./storeLoader";
import { getT } from "@/i18n/server";

// Store pages are rendered per request from the store in the address, so branding and
// catalogue edits show up without a rebuild.
export const dynamic = "force-dynamic";

// Everything under /<store slug> keeps the pharmacy's theme and header (plan module 4.2).
export async function generateMetadata({ params }: StoreRouteParams): Promise<Metadata> {
  const t = await getT();
  const { storeSlug } = await params;
  let store;
  try {
    store = await loadStoreBySlug(storeSlug);
  } catch {
    // The page itself reports the error; keep metadata generic.
    return { title: "Lylac One" };
  }
  if (!store) return { title: `${t("Store not found")} | Lylac One` };
  const seo = store.configuration?.seo;
  const description =
    seo?.metaDescription || store.description || t("Order medicines from {name}.", { name: store.name });
  const title = seo?.metaTitle || `${store.name} | Lylac One`;
  const image = seo?.ogImage || store.image || undefined;
  return {
    title: { default: title, template: `%s | ${store.name}` },
    description,
    keywords: seo?.metaKeywords || undefined,
    openGraph: {
      title: seo?.ogTitle || title,
      description: seo?.ogDescription || description,
      images: image ? [{ url: image, alt: store.name }] : undefined,
      type: "website",
      siteName: "Lylac One",
    },
    twitter: {
      card: image ? "summary_large_image" : "summary",
      title,
      description,
      images: image ? [image] : undefined,
    },
  };
}

export default async function StoreLayout({
  params,
  children,
}: StoreRouteParams & { children: React.ReactNode }) {
  const { storeSlug } = await params;
  const store = await loadStoreBySlug(storeSlug);
  if (!store) notFound();
  return <StoreShell store={store}>{children}</StoreShell>;
}
