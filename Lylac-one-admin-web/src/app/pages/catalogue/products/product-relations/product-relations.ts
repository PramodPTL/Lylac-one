/**
 * The product form's related and bought-together lists (storefront plan §8.8): which kinds there
 * are, how many of each, and which search results can still be added.
 */
export const RELATION_TYPES = ['RELATED_ITEM', 'BUNDLED_ITEM'] as const;
export type RelationType = typeof RELATION_TYPES[number];
export const RELATIONS_MAX = 10;

export interface LinkedProduct {
  id: number;
  sku: string;
  name: string;
  published: boolean;
}

/** A product row from the list API as a linked product (its name, else its SKU). */
export const asLinkedProduct = (row: any): LinkedProduct | null => {
  const id = Number(row?.id);
  if (!Number.isInteger(id) || id <= 0) {
    return null;
  }
  const described = Array.isArray(row?.descriptions) ? row.descriptions[0]?.name : null;
  const name = row?.name || row?.description?.name || described || row?.sku || String(id);
  const published = row?.published !== false && row?.visible !== false && row?.available !== false;
  return { id, sku: row?.sku || '', name: String(name), published };
};

/** Search results that can be added: not the product itself and not already linked. */
export const addable = (rows: any[], productId: number, linked: LinkedProduct[]): LinkedProduct[] =>
  (Array.isArray(rows) ? rows : [])
    .map(asLinkedProduct)
    .filter((row): row is LinkedProduct => !!row && row.id !== productId && !linked.some(item => item.id === row.id));

/** The rows of a list answer, whether the API sent a page or a bare array. */
export const productRows = (answer: any): any[] =>
  Array.isArray(answer) ? answer : Array.isArray(answer?.products) ? answer.products : [];
