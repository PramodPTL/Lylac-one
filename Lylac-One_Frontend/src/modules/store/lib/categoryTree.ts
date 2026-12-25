// The store's categories as a tree (storefront plan §8.4): the categories page shows it with
// product counts, and a category page shows its picture, description and subcategories.
import type { NormalizedCategory } from "@/modules/medicine/services/medicine.service";
import type { ReadableCategory } from "@/types/api";

export interface CategoryNode {
  id: number;
  name: string;
  image: string | null;
  description: string | null;
  productCount: number | null;
  children: CategoryNode[];
}

function fromReadable(category: ReadableCategory): CategoryNode | null {
  if (typeof category.id !== "number" || category.visible === false) return null;
  return {
    id: category.id,
    name: category.description?.name || category.code || "",
    image: category.image || null,
    description: category.description?.description || null,
    productCount: typeof category.productCount === "number" ? category.productCount : null,
    children: (category.children || []).flatMap((child) => fromReadable(child) ?? []),
  };
}

/**
 * Root categories with their children. The API answers roots with nested children; a category
 * whose parent is also in the list is placed under it instead of at the top.
 */
export function categoryTree(categories: NormalizedCategory[]): CategoryNode[] {
  const ids = new Set(categories.map((category) => category.id));
  const node = (category: NormalizedCategory): CategoryNode => {
    const nested = category.children.flatMap((child) => fromReadable(child) ?? []);
    const placed = categories.filter((other) => other.parentId === category.id).map(node);
    const placedIds = new Set(placed.map((child) => child.id));
    return {
      id: category.id,
      name: category.name || category.code || "",
      image: category.image || null,
      description: category.description || null,
      productCount: typeof category.productCount === "number" ? category.productCount : null,
      children: [...placed, ...nested.filter((child) => !placedIds.has(child.id))],
    };
  };
  return categories.filter((category) => category.parentId == null || !ids.has(category.parentId)).map(node);
}

/** A category anywhere in the tree, or null. */
export function findCategory(tree: CategoryNode[], id: number): CategoryNode | null {
  const queue = [...tree];
  while (queue.length) {
    const entry = queue.shift()!;
    if (entry.id === id) return entry;
    queue.push(...entry.children);
  }
  return null;
}
