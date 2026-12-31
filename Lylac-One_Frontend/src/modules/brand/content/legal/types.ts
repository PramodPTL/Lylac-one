import type { CompanyFactName } from "../company";

export type LegalSection = {
  heading: string;
  paragraphs?: string[];
  list?: string[];
  /** Company facts shown under the text, read from content/company.ts. */
  facts?: CompanyFactName[];
};

export type LegalDocument = {
  /** The last part of the address: /legal/<slug>. */
  slug: string;
  title: string;
  summary: string;
  /** True only after a lawyer has checked the text. A public build stops while any is false. */
  reviewed: boolean;
  /** The day the text last changed, YYYY-MM-DD. */
  updated: string;
  sections: LegalSection[];
};
