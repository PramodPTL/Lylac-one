import { describe, expect, it } from "vitest";
import { jsonLdText } from "@/modules/product/lib/productInfo";
import { articleData, breadcrumbData, pharmacyData } from "./structuredData";

describe("structured data (storefront plan R6)", () => {
  it("describes a pharmacy with what the store has", () => {
    const data = pharmacyData({ name: "City Care", url: "https://shop.example.in/city-care", phone: "+91 20 5550 1234",
      address: "1 Market Road, Pune, 411001" });
    expect(data["@type"]).toBe("Pharmacy");
    expect(data.telephone).toBe("+91 20 5550 1234");
    expect(data.address).toEqual({ "@type": "PostalAddress", streetAddress: "1 Market Road, Pune, 411001", addressCountry: "IN" });
    expect(pharmacyData({ name: "Bare", url: "https://x.test/bare" }).address).toBeUndefined();
  });

  it("numbers breadcrumbs from 1", () => {
    const data = breadcrumbData([{ name: "City Care", url: "https://x.test/city-care" }, { name: "Vitamins", url: "https://x.test/city-care/category/4" }]);
    expect((data.itemListElement as { position: number; name: string }[]).map((i) => [i.position, i.name])).toEqual([[1, "City Care"], [2, "Vitamins"]]);
  });

  it("names an article's reviewer and review date, and escapes script endings", () => {
    const data = articleData({ title: "Storing </script> medicines", summary: "S", url: "https://x.test/health/s", author: "Lylac-One editorial team",
      reviewer: { name: "A Reviewer", qualification: "B.Pharm" }, publishedAt: "2026-03-03T10:00:00Z", reviewedAt: "2026-03-01T10:00:00Z" });
    expect(data["@type"]).toBe("MedicalWebPage");
    expect(data.reviewedBy).toEqual({ "@type": "Person", name: "A Reviewer", jobTitle: "B.Pharm" });
    expect(data.lastReviewed).toBe("2026-03-01");
    expect(jsonLdText(data)).not.toContain("</script>");
  });
});
