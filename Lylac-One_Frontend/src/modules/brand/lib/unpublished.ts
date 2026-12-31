import { notFound } from "next/navigation";
import { previewScreensOn } from "@/lib/previewScreens";
import { BRAND_PAGES, type BrandPage } from "./brandPaths";

/**
 * Answers 404 for a page that is built but not published. NEXT_PUBLIC_SHOW_PREVIEW_SCREENS=true shows
 * it, for design work; menus, the footer and the sitemap leave it out either way.
 */
export function requirePublished(page: BrandPage): void {
  if (!BRAND_PAGES[page].ready && !previewScreensOn()) notFound();
}
