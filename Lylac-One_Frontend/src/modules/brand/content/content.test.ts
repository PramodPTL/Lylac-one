import { describe, expect, it } from "vitest";
import { company, contactHref, sampleFacts } from "./company";
import { FEATURE_GROUPS, featureGroup, liveFeatureGroups } from "./features";
import { STORIES } from "./stories";
import { UPDATES } from "./updates";
import { BRAND_PAGES } from "../lib/brandPaths";
import { PLANS, PLANS_ARE_EXAMPLES, planRows } from "./pricing";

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

  it("says one thing about every live feature, and has no page for a group that is not there", () => {
    for (const feature of liveFeatureGroups().flatMap((group) => group.features)) expect(feature.text, feature.name).toMatch(/.{20,}\.$/);
    expect(featureGroup("sell-online")?.features.every((feature) => feature.status === "live")).toBe(true);
    expect(featureGroup("nothing")).toBeUndefined();
  });

  it("drops a group with nothing live", () => {
    expect(liveFeatureGroups([{ id: "x", name: "X", summary: "", features: [{ name: "Y", status: "planned" }] }])).toEqual([]);
  });

  it("makes no GST claim beyond billing and reports", () => {
    expect(JSON.stringify(FEATURE_GROUPS)).not.toMatch(/compliant|files? your returns/i);
  });
});

describe("example plans", () => {
  it("have no price, and hold only features that exist", () => {
    expect(PLANS_ARE_EXAMPLES).toBe(true);
    expect(PLANS.map((plan) => plan.monthlyPrice)).toEqual([null, null, null]);
    for (const id of PLANS.flatMap((plan) => plan.groups)) expect(featureGroup(id), id).toBeDefined();
  });

  it("compare by feature group", () => {
    const rows = planRows();
    expect(rows[0]).toMatchObject({ group: { id: "sell-online" }, included: [true, true, true] });
    expect(rows.find((row) => row.group.id === "team")?.included).toEqual([false, false, true]);
  });
});

describe("stories and updates", () => {
  it("publish no stories page while there is no story", () => {
    if (STORIES.length === 0) expect(BRAND_PAGES.stories).toMatchObject({ ready: false, unpublished: true });
  });

  it("list the updates newest first, each with a real date", () => {
    const dates = UPDATES.map((update) => update.date);
    expect(dates).toEqual([...dates].sort().reverse());
    for (const date of dates) expect(new Date(`${date}T00:00:00Z`).toISOString().slice(0, 10)).toBe(date);
  });
});
