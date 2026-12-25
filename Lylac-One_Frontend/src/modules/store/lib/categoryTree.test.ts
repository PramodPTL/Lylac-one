import { describe, expect, it } from "vitest";
import type { NormalizedCategory } from "@/modules/medicine/services/medicine.service";
import { categoryTree, findCategory } from "./categoryTree";

const category = (id: number, name: string, extra: Partial<NormalizedCategory> = {}): NormalizedCategory => ({
  id,
  code: name.toUpperCase(),
  name,
  slug: name,
  children: [],
  ...extra,
});

describe("the store's category tree (storefront plan §8.4)", () => {
  it("keeps nested children, drops hidden ones and carries counts", () => {
    const tree = categoryTree([
      category(1, "Pain", {
        productCount: 3,
        children: [
          { id: 11, code: "HEAD", description: { name: "Headache" }, productCount: 2, visible: true },
          { id: 12, code: "OLD", description: { name: "Old" }, visible: false },
        ],
      }),
    ]);
    expect(tree).toHaveLength(1);
    expect(tree[0].productCount).toBe(3);
    expect(tree[0].children.map((child) => child.name)).toEqual(["Headache"]);
    expect(findCategory(tree, 11)?.productCount).toBe(2);
    expect(findCategory(tree, 12)).toBeNull();
  });

  it("places a listed category under its listed parent, once", () => {
    const tree = categoryTree([
      category(1, "Wellness", { children: [{ id: 2, code: "VIT", description: { name: "Vitamins" } }] }),
      category(2, "Vitamins", { parentId: 1, image: "/static/files/CITY/IMAGE/vit.png" }),
    ]);
    expect(tree.map((node) => node.id)).toEqual([1]);
    expect(tree[0].children).toHaveLength(1);
    expect(tree[0].children[0].image).toBe("/static/files/CITY/IMAGE/vit.png");
  });
});
