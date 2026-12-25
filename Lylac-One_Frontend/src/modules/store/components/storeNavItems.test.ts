import { describe, expect, it } from "vitest";
import { defaultStoreNavItems } from "./StoreHeader";

// Storefront plan R0, P13: the default menu links only what the store page has.
describe("defaultStoreNavItems", () => {
  it("never links a Health Products section, which does not exist", () => {
    const ids = defaultStoreNavItems({ hasOffers: true }).map((item) => item.id);
    expect(ids).not.toContain("health-products");
  });

  it("links Offers only when the store shows an offer", () => {
    expect(defaultStoreNavItems({ hasOffers: false }).map((item) => item.id)).not.toContain("offers");
    expect(defaultStoreNavItems({ hasOffers: true }).map((item) => item.id)).toContain("offers");
  });
});
