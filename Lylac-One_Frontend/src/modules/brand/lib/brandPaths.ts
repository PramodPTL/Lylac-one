// The addresses of Lylac-One's own pages (brand site plan, "Sitemap"). A page is listed here with
// `ready: false` until its phase ships; menus and the footer leave it out until then, so no link
// opens a missing page. brandPaths.test.ts checks `ready` against the files in src/app.

type BrandPageEntry = { path: string; ready: boolean };

export const BRAND_PAGES = {
  forPharmacies: { path: "/for-pharmacies", ready: false },
  demo: { path: "/for-pharmacies/demo", ready: false },
  features: { path: "/for-pharmacies/features", ready: false },
  pricing: { path: "/for-pharmacies/pricing", ready: false },
  howItWorks: { path: "/how-it-works", ready: true },
  help: { path: "/help", ready: false },
  contact: { path: "/contact", ready: false },
  about: { path: "/about", ready: false },
  trust: { path: "/trust", ready: false },
  privacy: { path: "/legal/privacy", ready: false },
  terms: { path: "/legal/terms", ready: false },
  refunds: { path: "/legal/refunds", ready: false },
  delivery: { path: "/legal/delivery", ready: false },
  prescriptions: { path: "/legal/prescriptions", ready: false },
  cookies: { path: "/legal/cookies", ready: false },
  grievance: { path: "/legal/grievance", ready: false },
  medicines: { path: "/medicines", ready: false },
  categories: { path: "/categories", ready: false },
  account: { path: "/account", ready: false },
  pharmacies: { path: "/pharmacies", ready: false },
  stories: { path: "/stories", ready: false },
  updates: { path: "/updates", ready: false },
} satisfies Record<string, BrandPageEntry>;

export type BrandPage = keyof typeof BRAND_PAGES;

/** The page's address, or null while it is not built. */
export function brandPath(page: BrandPage, pages: Record<BrandPage, BrandPageEntry> = BRAND_PAGES): string | null {
  const entry = pages[page];
  return entry.ready ? entry.path : null;
}
