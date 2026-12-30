import { describe, expect, it } from "vitest";
import { company, contactHref, sampleFacts } from "./company";
import { FEATURE_GROUPS, liveFeatureGroups } from "./features";

describe("company facts", () => {
  it("lists the values that are still samples", () => {
    expect(sampleFacts({ a: { value: "x", sample: true }, b: { value: "y", sample: false } })).toEqual(["a"]);
  });

  it("gives no link for a sample, and the right one for a real value", () => {
    const real = (value: string) => ({ value, sample: false });
    expect(contactHref("phone", { value: "+91 00000 00000", sample: true })).toBeNull();
    expect(contactHref("phone", real("+91 98765 43210"))).toBe("tel:+919876543210");
    expect(contactHref("whatsapp", real("+91 98765 43210"))).toBe("https://wa.me/919876543210");
    expect(contactHref("email", real("help@lylac-one.example"))).toBe("mailto:help@lylac-one.example");
  });

  it("marks every placeholder as a sample", () => {
    for (const [name, fact] of Object.entries(company)) {
      if (/sample|example\.com|00000/i.test(fact.value)) expect(fact.sample, name).toBe(true);
    }
  });
});

describe("features", () => {
  const shown = liveFeatureGroups().flatMap((group) => group.features.map((feature) => feature.name));

  it("shows live features only", () => {
    expect(shown).toContain("Barcode and name search");
    for (const name of [
      "Purchase orders", "Quotations", "Offline billing", "Batch recall", "Transfers between branches",
      "Bank statement matching", "SMS and WhatsApp alerts",
    ]) {
      expect(FEATURE_GROUPS.flatMap((group) => group.features).map((feature) => feature.name)).toContain(name);
      expect(shown).not.toContain(name);
    }
  });

  it("drops a group with nothing live", () => {
    expect(liveFeatureGroups([{ id: "x", name: "X", summary: "", features: [{ name: "Y", status: "planned" }] }])).toEqual([]);
  });

  it("makes no GST claim beyond billing and reports", () => {
    expect(JSON.stringify(FEATURE_GROUPS)).not.toMatch(/compliant|files? your returns/i);
  });
});
