import { describe, expect, it } from "vitest";
import { isStoreSlug, normalizeStoreSlug, productKey, productSegment, storePaths } from "./storeSlug";

describe("store slugs", () => {
  it("accepts what the backend accepts", () => {
    expect(isStoreSlug("rajaram-medical")).toBe(true);
    expect(isStoreSlug("default")).toBe(true);
    expect(isStoreSlug("ab")).toBe(true);
  });

  it("refuses reserved words and bad shapes without a lookup", () => {
    for (const slug of ["cart", "search", "customer", "a", "raja--ram", "-raja", "favicon.ico", "x".repeat(61)]) {
      expect(isStoreSlug(slug)).toBe(false);
    }
  });

  it("normalizes a URL segment", () => {
    expect(normalizeStoreSlug("Rajaram-Medical")).toBe("rajaram-medical");
    expect(normalizeStoreSlug("%20city%20")).toBe("city");
    expect(normalizeStoreSlug(undefined)).toBe("");
    expect(normalizeStoreSlug("%E0%A4")).toBe("%e0%a4");
  });

  it("builds the store routes", () => {
    expect(storePaths.home("city")).toBe("/city");
    expect(storePaths.product("city", "paracetamol-500")).toBe("/city/product/paracetamol-500");
    expect(storePaths.category("city", 7)).toBe("/city/category/7");
    expect(storePaths.category("city", 7, 3)).toBe("/city/category/7?page=3");
    expect(storePaths.search("city", " cough syrup ")).toBe("/city/search?q=cough%20syrup");
    expect(storePaths.search("city")).toBe("/city/search");
    expect(storePaths.section("city", "contact")).toBe("/city#contact");
  });
});

describe("product links", () => {
  it("uses the friendly URL, or product-<id> without one", () => {
    expect(productSegment({ id: 7, slug: "paracetamol-500" })).toBe("paracetamol-500");
    expect(productSegment({ id: 9, slug: "" })).toBe("product-9");
  });

  it("reads product-<id> back as the id and leaves friendly URLs alone", () => {
    expect(productKey("product-9")).toBe("9");
    expect(productKey("paracetamol-500")).toBe("paracetamol-500");
    expect(productKey("product-x")).toBe("product-x");
  });
});
