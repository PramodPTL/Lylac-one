// What the product page shows beyond the buy box (customer frontend Phase 5a, 5.5 and 5.8): the
// drug schedule in plain words, highlights, specifications and the page's structured data. Every
// value comes from the backend's product; nothing is filled in when a field is empty.

import type { ReadableProduct } from "@/types/api";
import { msg } from "@/i18n/translate";

/**
 * Plain explanations of the schedule codes a store can set (the provisional `PharmacySchedules`
 * list: OTC, G, H, H1, X). Facts about how the medicine is sold, not medical advice.
 */
const SCHEDULES: Record<string, { label: string; explanation: string }> = {
  OTC: { label: msg("Over the counter"), explanation: msg("Sold without a prescription.") },
  G: { label: msg("Schedule G"), explanation: msg("To be taken only under medical supervision.") },
  H: { label: msg("Schedule H"), explanation: msg("Sold only on a prescription from a registered medical practitioner.") },
  H1: {
    label: msg("Schedule H1"),
    explanation: msg("Sold only on a prescription; the pharmacy keeps a record of the sale."),
  },
  X: {
    label: msg("Schedule X"),
    explanation: msg("Sold only on a prescription; the pharmacy keeps a copy of the prescription."),
  },
};

/** The schedule's label and explanation, or null when none is set. An unknown code is shown as is. */
export function scheduleInfo(code: string | null | undefined): { label: string; explanation: string | null } | null {
  const value = code?.trim().toUpperCase();
  if (!value) return null;
  const known = SCHEDULES[value];
  return known ? known : { label: `Schedule ${value}`, explanation: null };
}

/** The product's highlights as separate points: one per line, bullets and dashes removed. */
export function highlightPoints(text: string | null | undefined): string[] {
  if (!text) return [];
  return text
    .replace(/<br\s*\/?>/gi, "\n")
    .replace(/<\/?(li|p|ul|ol)[^>]*>/gi, "\n")
    .replace(/<[^>]+>/g, "")
    .split(/\r?\n/)
    .map((line) => line.replace(/^\s*(?:[-*•·]|\d+[.)])\s*/, "").trim())
    .filter(Boolean)
    .slice(0, 12);
}

/** Text from a field that may hold simple HTML, as plain paragraphs. */
export function plainText(text: string | null | undefined): string {
  if (!text) return "";
  return text
    .replace(/<br\s*\/?>/gi, "\n")
    .replace(/<\/(p|div|li)>/gi, "\n")
    .replace(/<[^>]+>/g, "")
    .replace(/&nbsp;/g, " ")
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

export interface SpecRow {
  label: string;
  value: string;
}

interface ProductSpecifications {
  height?: number | string | null;
  weight?: number | string | null;
  length?: number | string | null;
  width?: number | string | null;
  model?: string | null;
  dimensionUnitOfMeasure?: string | null;
  weightUnitOfMeasure?: string | null;
}

interface ProductProperty {
  code?: string | null;
  property?: { name?: string | null; code?: string | null } | null;
  propertyValue?: { name?: string | null; code?: string | null; values?: { name?: string | null }[] | null } | null;
}

/** The fields of the backend's product the specifications table reads. */
export type SpecSource = Pick<ReadableProduct, "description"> & {
  productSpecifications?: ProductSpecifications | null;
  properties?: ProductProperty[] | null;
};

const DIMENSION_UNITS = new Set(["cm", "ft", "in", "m"]);
const WEIGHT_UNITS = new Set(["kg", "lb", "g"]);

const positive = (value: unknown): number | null => {
  const n = typeof value === "number" ? value : Number(value);
  return Number.isFinite(n) && n > 0 ? n : null;
};

/**
 * Rows for the specifications table: pack, size, weight and model when set (no zero-filled
 * dimensions), then the store's product properties. Units only when the store set one.
 */
export function specificationRows(product: SpecSource | null | undefined): SpecRow[] {
  if (!product) return [];
  const rows: SpecRow[] = [];
  const pack = product.description?.title?.trim();
  if (pack) rows.push({ label: msg("Pack"), value: pack });
  const spec = product.productSpecifications || {};
  const dimensionUnit = DIMENSION_UNITS.has(String(spec.dimensionUnitOfMeasure)) ? ` ${spec.dimensionUnitOfMeasure}` : "";
  const sides = [positive(spec.length), positive(spec.width), positive(spec.height)];
  if (sides.every((side) => side !== null)) {
    rows.push({ label: msg("Size (L × W × H)"), value: `${sides.join(" × ")}${dimensionUnit}` });
  } else {
    const named: [string, number | null][] = [
      [msg("Length"), sides[0]],
      [msg("Width"), sides[1]],
      [msg("Height"), sides[2]],
    ];
    named.forEach(([label, value]) => value !== null && rows.push({ label, value: `${value}${dimensionUnit}` }));
  }
  const weight = positive(spec.weight);
  if (weight !== null) {
    const unit = WEIGHT_UNITS.has(String(spec.weightUnitOfMeasure)) ? ` ${spec.weightUnitOfMeasure}` : "";
    rows.push({ label: msg("Weight"), value: `${weight}${unit}` });
  }
  const model = spec.model?.trim();
  if (model) rows.push({ label: msg("Model"), value: model });
  for (const property of product.properties || []) {
    const label = (property.property?.name || property.property?.code || property.code || "").trim();
    const value = (
      property.propertyValue?.name ||
      property.propertyValue?.values?.find((entry) => entry?.name)?.name ||
      property.propertyValue?.code ||
      ""
    ).trim();
    if (label && value) rows.push({ label, value });
  }
  return rows;
}

/** schema.org Product data for the page, from real fields only. */
export function productJsonLd(input: {
  name: string;
  url: string;
  image?: string | null;
  description?: string | null;
  sku?: string | null;
  brand?: string | null;
  price: number;
  currency?: string | null;
  inStock: boolean;
  storeName: string;
  rating?: number | null;
  ratingCount?: number;
}): Record<string, unknown> {
  const data: Record<string, unknown> = {
    "@context": "https://schema.org",
    "@type": "Product",
    name: input.name,
    url: input.url,
  };
  if (input.image) data.image = [input.image];
  const description = plainText(input.description).slice(0, 500);
  if (description) data.description = description;
  if (input.sku) data.sku = input.sku;
  if (input.brand) data.brand = { "@type": "Brand", name: input.brand };
  if (input.price > 0) {
    data.offers = {
      "@type": "Offer",
      price: input.price.toFixed(2),
      priceCurrency: input.currency || "INR",
      availability: input.inStock ? "https://schema.org/InStock" : "https://schema.org/OutOfStock",
      seller: { "@type": "Organization", name: input.storeName },
      url: input.url,
    };
  }
  if (input.rating && input.ratingCount && input.ratingCount > 0) {
    data.aggregateRating = { "@type": "AggregateRating", ratingValue: input.rating, reviewCount: input.ratingCount };
  }
  return data;
}

/**
 * JSON for a <script type="application/ld+json">: "<", ">" and "&" are escaped, so text a store
 * typed can never close the script element.
 */
export function jsonLdText(data: unknown): string {
  return JSON.stringify(data)
    .replace(/</g, "\\u003c")
    .replace(/>/g, "\\u003e")
    .replace(/&/g, "\\u0026")
    .replace(/\u2028/g, "\\u2028")
    .replace(/\u2029/g, "\\u2029");
}

/** The nonce in a Content-Security-Policy header (set by src/proxy.ts), or undefined. */
export function nonceFromPolicy(policy: string | null | undefined): string | undefined {
  return policy?.match(/'nonce-([A-Za-z0-9+/=_-]+)'/)?.[1];
}
