// Which sections a store's home page shows, in what order (storefront plan §7.6).
import type { ConfigRecord } from "../lib/storeExperience";
import { audienceAllows, isLive, parseSettings, settingsVersion, type SectionSettings } from "./settings";

export interface PlacedSection {
  /** Stable React key. */
  key: string;
  type: string;
  record?: ConfigRecord;
  settings: SectionSettings;
  /** The first product row of an arranged page; only it offers a retry when loading fails. */
  firstRow?: boolean;
}

const typeOf = (record: ConfigRecord) => (record.sectionType || "").toUpperCase();

/**
 * A store is "arranged" once the new home page editor has saved its sections, which marks them
 * with settings version 1. Until then it keeps today's page.
 */
export function isArranged(records: ConfigRecord[]): boolean {
  return records.some((record) => settingsVersion(parseSettings(record.configuration)) >= 1);
}

/**
 * Today's page as sections, in today's order (the default layout): the hero, the store's offers,
 * its banners, categories, featured products, the catalogue with its category rows, buy again,
 * the reasons to choose the store and its information. Code, not rows saved for every store.
 */
export function defaultLayout(records: ConfigRecord[]): PlacedSection[] {
  const banners = records.filter((record) => ["BANNER", "IMAGE"].includes(typeOf(record)));
  return [
    { key: "hero", type: "HERO", settings: {} },
    { key: "offers", type: "OFFER_LIST", settings: {} },
    ...banners.map((record, index) => ({
      key: `banner-${record.id ?? index}-${record.displayOrder ?? index}`,
      type: "BANNER",
      record,
      settings: parseSettings(record.configuration),
    })),
    { key: "categories", type: "CATEGORIES", settings: {} },
    { key: "featured", type: "PRODUCT_ROW", settings: { source: "FEATURED" } },
    { key: "catalogue", type: "CATALOGUE", settings: {} },
    { key: "buy-again", type: "BUY_AGAIN", settings: {} },
    { key: "features", type: "FEATURES", settings: {} },
    { key: "store-info", type: "STORE_INFO", settings: {} },
  ];
}

/**
 * An arranged store's sections: switched on, inside their dates, meant for this shopper, in
 * display order. Ties keep their saved order.
 */
export function arrangedLayout(records: ConfigRecord[], now: Date, signedIn: boolean): PlacedSection[] {
  const placed: PlacedSection[] = records
    .map((record, index) => ({ record, index, settings: parseSettings(record.configuration) }))
    .filter(({ record, settings }) => record.active !== false && isLive(settings, now) && audienceAllows(settings, signedIn))
    .sort((a, b) => (a.record.displayOrder ?? 0) - (b.record.displayOrder ?? 0) || a.index - b.index)
    .map(({ record, index, settings }) => ({
      key: `${typeOf(record)}-${record.id ?? index}-${index}`,
      type: typeOf(record),
      record,
      settings,
    }));
  const firstRow = placed.find((section) => section.type === "PRODUCT_ROW");
  if (firstRow) firstRow.firstRow = true;
  return placed;
}

/** The sections to draw: the arranged list when the store has one, else today's page. */
export function homeLayout(records: ConfigRecord[], now: Date, signedIn: boolean): PlacedSection[] {
  return isArranged(records) ? arrangedLayout(records, now, signedIn) : defaultLayout(records);
}

/**
 * The store's suggested search terms (its SEARCH_TERMS section, storefront plan §8.5), for the
 * search box before anything is typed. Only an arranged store's live section counts; at most 6
 * terms of up to 40 characters, as the backend allows.
 */
export function suggestedSearchTerms(records: ConfigRecord[], now: Date, signedIn: boolean): string[] {
  if (!isArranged(records)) return [];
  const section = arrangedLayout(records, now, signedIn).find((placed) => placed.type === "SEARCH_TERMS");
  const terms = section?.settings.terms;
  if (!Array.isArray(terms)) return [];
  return terms
    .filter((term): term is string => typeof term === "string")
    .map((term) => term.trim())
    .filter((term) => term.length > 0 && term.length <= 40)
    .slice(0, 6);
}
