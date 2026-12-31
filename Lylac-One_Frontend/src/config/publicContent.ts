/**
 * Lylac-One: stops a build for a public address while brand content is unfinished (brand site plan,
 * module 1.2). A build is public when NEXT_PUBLIC_SITE_URL names an address other than this
 * computer; local, CI and demo builds do not set it, so they are not affected.
 *
 * next.config.ts loads this file, so it and the content files it reads use relative imports only.
 */
import { company, sampleFacts, type CompanyFact } from "../modules/brand/content/company";
import { LEGAL_DOCUMENTS, unreviewedDocuments } from "../modules/brand/content/legal/documents";
import type { LegalDocument } from "../modules/brand/content/legal/types";
import { PLANS_ARE_EXAMPLES } from "../modules/brand/content/pricing";
import { BRAND_PAGES } from "../modules/brand/lib/brandPaths";

type Env = Record<string, string | undefined>;

export function isPublicSite(env: Env): boolean {
  const value = env.NEXT_PUBLIC_SITE_URL?.trim();
  if (!value) return false;
  try {
    const host = new URL(value).hostname;
    return !(host === "localhost" || host.endsWith(".localhost") || host === "[::1]" || /^127(\.\d+){3}$/.test(host));
  } catch {
    // An address that cannot be read may be a public one: check rather than let it through.
    return true;
  }
}

/** What still has to be finished before a public build, one line each. */
export function findUnfinishedContent(
  facts: Record<string, CompanyFact> = company,
  documents: LegalDocument[] = LEGAL_DOCUMENTS,
  examplePlansShown: boolean = BRAND_PAGES.pricing.ready && PLANS_ARE_EXAMPLES,
): string[] {
  return [
    ...sampleFacts(facts).map((name) => `company.${name} is a sample value (src/modules/brand/content/company.ts).`),
    ...unreviewedDocuments(documents).map(
      (document) => `/legal/${document.slug} is a draft no lawyer has reviewed (src/modules/brand/content/legal/documents.ts).`,
    ),
    ...(examplePlansShown ? ["/for-pharmacies/pricing is published with example plans (src/modules/brand/content/pricing.ts)."] : []),
  ];
}

export function checkPublicContent(env: Env = process.env, unfinished: string[] = findUnfinishedContent()): void {
  if (!isPublicSite(env) || unfinished.length === 0) return;
  throw new Error(
    `This build is for a public address (NEXT_PUBLIC_SITE_URL=${env.NEXT_PUBLIC_SITE_URL}), but brand content is unfinished:\n  - ` +
      unfinished.join("\n  - ") +
      "\nPut in the real values, or leave NEXT_PUBLIC_SITE_URL unset for a local or demo build.",
  );
}
