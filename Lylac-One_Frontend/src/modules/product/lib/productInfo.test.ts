import { describe, expect, it } from "vitest";
import {
  highlightPoints,
  jsonLdText,
  nonceFromPolicy,
  packLine,
  plainText,
  productJsonLd,
  scheduleInfo,
  soldAsText,
  specificationRows,
} from "./productInfo";
import { createTranslate } from "@/i18n/translate";

describe("scheduleInfo", () => {
  it("explains the known codes and shows an unknown one as is", () => {
    expect(scheduleInfo("h1")).toEqual({
      label: "Schedule H1",
      explanation: "Sold only on a prescription; the pharmacy keeps a record of the sale.",
    });
    expect(scheduleInfo("OTC")?.label).toBe("Over the counter");
    expect(scheduleInfo("Z")).toEqual({ label: "Schedule Z", explanation: null });
    expect(scheduleInfo("  ")).toBeNull();
    expect(scheduleInfo(null)).toBeNull();
  });
});

describe("highlightPoints", () => {
  it("splits lines and list markup and drops bullets", () => {
    expect(highlightPoints("- Fast relief\n• Sugar free\n\n2) Pack of 10")).toEqual(["Fast relief", "Sugar free", "Pack of 10"]);
    expect(highlightPoints("<ul><li>One</li><li>Two <b>bold</b></li></ul>")).toEqual(["One", "Two bold"]);
    expect(highlightPoints("")).toEqual([]);
  });
});

describe("plainText", () => {
  it("removes tags and decodes the common entities", () => {
    expect(plainText("<p>Take&nbsp;with water</p><p>A &amp; B</p>")).toBe("Take with water\nA & B");
    expect(plainText(null)).toBe("");
  });
});

describe("specificationRows", () => {
  it("lists only real values, with units when the store set them", () => {
    expect(
      specificationRows({
        description: { title: "Strip of 10 tablets" },
        productSpecifications: { length: 10, width: 5, height: 2, weight: 0.05, dimensionUnitOfMeasure: "cm", weightUnitOfMeasure: "kg" },
        properties: [
          { property: { name: "Form" }, propertyValue: { values: [{ name: "Tablet" }] } },
          { property: { name: "Empty" }, propertyValue: {} },
        ],
      }),
    ).toEqual([
      { label: "Pack", value: "Strip of 10 tablets" },
      { label: "Size (L × W × H)", value: "10 × 5 × 2 cm" },
      { label: "Weight", value: "0.05 kg" },
      { label: "Form", value: "Tablet" },
    ]);
  });

  it("leaves out zero dimensions and unknown units", () => {
    expect(
      specificationRows({ productSpecifications: { length: 0, width: 0, height: 4, weight: 0, dimensionUnitOfMeasure: "cu" } }),
    ).toEqual([{ label: "Height", value: "4" }]);
    expect(specificationRows({})).toEqual([]);
    expect(specificationRows(null)).toEqual([]);
  });
});

describe("structured data", () => {
  it("is built from real fields and cannot close its script element", () => {
    const data = productJsonLd({
      name: "Tablets </script><script>alert(1)</script>",
      url: "https://shop.test/city-care/product/x",
      price: 30,
      inStock: true,
      storeName: "City Care",
      description: "<b>Fast</b> & gentle",
      ratingCount: 0,
    });
    expect(data.offers).toMatchObject({ price: "30.00", priceCurrency: "INR", availability: "https://schema.org/InStock" });
    expect(data.aggregateRating).toBeUndefined();
    expect(data.description).toBe("Fast & gentle");
    const text = jsonLdText(data);
    expect(text).not.toMatch(/[<>&]/);
    expect(JSON.parse(text).name).toBe("Tablets </script><script>alert(1)</script>");
  });

  it("reads the nonce from the policy", () => {
    expect(nonceFromPolicy("default-src 'self'; script-src 'self' 'nonce-abc123=' 'strict-dynamic'")).toBe("abc123=");
    expect(nonceFromPolicy(null)).toBeUndefined();
  });
});

describe("what one item is (units plan, phase 5)", () => {
  it("names a strip and the tablets in it, a bottle with its content, and a tin", () => {
    expect(soldAsText({ unit: "STRIP", factor: 12, baseUnit: "TABLET" })).toBe("1 strip · 12 tablets");
    expect(soldAsText({ unit: "BOTTLE", factor: 1, baseUnit: "BOTTLE", contentQuantity: 100, contentUnit: "ML" }))
      .toBe("1 bottle · 100 ml");
    expect(soldAsText({ unit: "TIN", factor: 1, baseUnit: "TIN" })).toBe("1 tin");
    expect(soldAsText({ unit: "STRIP", factor: 10, baseUnit: "CAPSULE" })).toBe("1 strip · 10 capsules");
  });

  it("is empty for a product with no unit setup, and the pack line keeps the store's title", () => {
    expect(soldAsText(null)).toBe("");
    expect(soldAsText({ unit: null })).toBe("");
    expect(packLine({ pack: "Strip of 10 tablets", soldAs: null })).toBe("Strip of 10 tablets");
    expect(packLine({ pack: "Strip of 10 tablets", soldAs: { unit: "STRIP", factor: 10, baseUnit: "TABLET" } }))
      .toBe("1 strip · 10 tablets");
  });

  it("puts the unit setup in the Pack row, and the title when there is none", () => {
    const soldAs = { unit: "STRIP", factor: 15, baseUnit: "TABLET" };
    expect(specificationRows({ description: { title: "Strip of 15" }, soldAs })[0])
      .toEqual({ label: "Pack", value: "1 strip · 15 tablets", soldAs });
    expect(specificationRows({ description: { title: "Strip of 15" } })[0]).toEqual({ label: "Pack", value: "Strip of 15" });
  });

  it("speaks the shopper's language", () => {
    const hindi = createTranslate("hi", { strip: "स्ट्रिप", tablets: "टैबलेट" });
    expect(soldAsText({ unit: "STRIP", factor: 12, baseUnit: "TABLET" }, hindi)).toBe("1 स्ट्रिप · 12 टैबलेट");
  });
});
