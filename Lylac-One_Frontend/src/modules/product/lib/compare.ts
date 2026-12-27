// Store-scoped comparison (customer frontend 5.1, decision D17: same store only on store pages).
// The list stays on the device under lylac-compare, as before; each entry carries its store, and a
// store page compares only that store's entries.

import { addToCompareList, COMPARE_MAX, sameProduct, type ProductId, type SavedRef } from "@/modules/saved/lib/savedItems";
import { scheduleInfo } from "./productInfo";
import { type Translate, english, msg } from "@/i18n/translate";

export type StoreCompareOutcome = "added" | "already" | "full" | "other-store";

const sameStore = (ref: SavedRef, storeCode: string) => (ref.storeCode || "").toUpperCase() === storeCode.toUpperCase();

/** The entries of one store, in the order they were added. */
export function storeEntries(refs: SavedRef[], storeCode: string): SavedRef[] {
  return refs.filter((ref) => sameStore(ref, storeCode));
}

/**
 * Adds a product of a store. When the list holds another store's products it is not changed and
 * the outcome is "other-store", so the page can offer to start a new comparison.
 */
export function addToStoreCompare(refs: SavedRef[], id: ProductId, storeCode: string): { refs: SavedRef[]; outcome: StoreCompareOutcome } {
  if (refs.some((ref) => !sameStore(ref, storeCode))) return { refs, outcome: "other-store" };
  return addToCompareList(refs, { id, storeCode }, COMPARE_MAX);
}

/** A new comparison holding only this product. */
export function startComparison(id: ProductId, storeCode: string): SavedRef[] {
  return [{ id, storeCode }];
}

export function removeFromCompare(refs: SavedRef[], id: ProductId, storeCode: string): SavedRef[] {
  return refs.filter((ref) => !(sameStore(ref, storeCode) && sameProduct(ref.id, id)));
}

export interface ComparedProduct {
  id: ProductId;
  name: string;
  brand: string;
  pack: string;
  price: number;
  mrp: number;
  discount: number;
  inStock: boolean;
  rx: boolean;
  /** Whether the pharmacy saved its pharmacy details (prescription, schedule) for this product. */
  pharmacySaved?: boolean;
  drugSchedule?: string | null;
  composition: string;
  rating: number | null;
  reviews: number;
}

export interface CompareRow {
  label: string;
  values: string[];
  /** True when the products do not all have the same value. */
  differs: boolean;
}

const money = (value: number) => `₹${Number.isInteger(value) ? value : value.toFixed(2)}`;

/** The comparison's rows; a row with no value for any product is left out (nothing is invented). */
export function compareRows(products: ComparedProduct[], t: Translate = english): CompareRow[] {
  const rows: [string, (p: ComparedProduct) => string][] = [
    [msg("Brand"), (p) => p.brand],
    [msg("Pack"), (p) => p.pack],
    [msg("Price"), (p) => (p.price > 0 ? money(p.price) : "")],
    [msg("MRP"), (p) => (p.mrp > p.price ? money(p.mrp) : "")],
    [msg("Discount"), (p) => (p.discount > 0 ? t("{discount}% off", { discount: p.discount }) : "")],
    [msg("Availability"), (p) => t(p.inStock ? "In stock" : "Out of stock")],
    // Same wording as the product page (6.3): "No" only when the pharmacy saved its details.
    [msg("Prescription needed"), (p) => t(p.rx ? "Yes" : p.pharmacySaved ? "No" : "Not marked")],
    [msg("Drug schedule"), (p) => t(scheduleInfo(p.drugSchedule)?.label ?? "")],
    [msg("Composition"), (p) => p.composition],
    [msg("Rating"), (p) => (p.reviews > 0 && p.rating !== null ? `${t("{rating} out of 5", { rating: p.rating })} (${p.reviews})` : "")],
  ];
  return rows
    .map(([label, read]) => {
      const values = products.map((product) => read(product).trim());
      return { label: t(label), values, differs: new Set(values).size > 1 };
    })
    .filter((row) => row.values.some(Boolean));
}
