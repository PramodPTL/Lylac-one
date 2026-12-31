// The addresses of Lylac-One's own pages (brand site plan, "Sitemap"). A page is listed here with
// `ready: false` until its phase ships; menus and the footer leave it out until then, so no link
// opens a missing page. brandPaths.test.ts checks `ready` against the files in src/app. A page with
// `unpublished` is built but has no real content yet: it answers 404 and nothing links to it (lib/unpublished.ts).

type BrandPageEntry = { path: string; ready: boolean; unpublished?: true };

export const BRAND_PAGES = {
  forPharmacies: { path: "/for-pharmacies", ready: true },
  demo: { path: "/for-pharmacies/demo", ready: true },
  features: { path: "/for-pharmacies/features", ready: true },
  pricing: { path: "/for-pharmacies/pricing", ready: false, unpublished: true },
  howItWorks: { path: "/how-it-works", ready: true },
  help: { path: "/help", ready: true },
  contact: { path: "/contact", ready: true },
  about: { path: "/about", ready: true },
  trust: { path: "/trust", ready: true },
  privacy: { path: "/legal/privacy", ready: true },
  terms: { path: "/legal/terms", ready: true },
  refunds: { path: "/legal/refunds", ready: true },
  delivery: { path: "/legal/delivery", ready: true },
  prescriptions: { path: "/legal/prescriptions", ready: true },
  cookies: { path: "/legal/cookies", ready: true },
  grievance: { path: "/legal/grievance", ready: true },
  medicines: { path: "/medicines", ready: true },
  categories: { path: "/categories", ready: true },
  account: { path: "/account", ready: true },
  pharmacies: { path: "/pharmacies", ready: true },
  stories: { path: "/stories", ready: false, unpublished: true },
  updates: { path: "/updates", ready: true },
} satisfies Record<string, BrandPageEntry>;

export type BrandPage = keyof typeof BRAND_PAGES;

/** The page's address, or null while it is not built. */
export function brandPath(page: BrandPage, pages: Record<BrandPage, BrandPageEntry> = BRAND_PAGES): string | null {
  const entry = pages[page];
  return entry.ready ? entry.path : null;
}
