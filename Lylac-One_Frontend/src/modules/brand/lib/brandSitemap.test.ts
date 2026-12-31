import { describe, expect, it } from "vitest";
import { organizationData } from "@/modules/seo/structuredData";
import { brandSitemapEntries } from "./brandSitemap";

describe("brand pages for search engines", () => {
  it("list ready pages only, and never the account", () => {
    const paths = brandSitemapEntries({
      about: { path: "/about", ready: true },
      stories: { path: "/stories", ready: false },
      account: { path: "/account", ready: true },
    }).map((entry) => entry.path);
    expect(paths).toEqual(["/", "/about"]);
  });

  it("list every help topic and article once the help centre is ready", () => {
    const paths = brandSitemapEntries({ help: { path: "/help", ready: true } }).map((entry) => entry.path);
    expect(paths).toEqual(expect.arrayContaining(["/help", "/help/ordering", "/help/ordering/place-an-order"]));
    expect(new Set(paths).size).toBe(paths.length);
  });

  it("list a page for each feature group, and no unpublished page", () => {
    const paths = brandSitemapEntries().map((entry) => entry.path);
    expect(paths).toEqual(expect.arrayContaining(["/for-pharmacies/features", "/for-pharmacies/features/sell-online"]));
    expect(paths).not.toContain("/for-pharmacies/pricing");
  });

  it("list a page for each city with a listed pharmacy", () => {
    const paths = brandSitemapEntries(undefined, ["Jodhpur", "Sri Ganganagar"]).map((entry) => entry.path);
    expect(paths).toEqual(expect.arrayContaining(["/pharmacies", "/pharmacies/jodhpur", "/pharmacies/sri-ganganagar", "/updates"]));
    expect(paths).not.toContain("/stories");
  });

  it("give organisation details without a sample value", () => {
    const real = (value: string) => ({ value, sample: false });
    const sample = (value: string) => ({ value, sample: true });
    const bare = organizationData("https://x.example", { legalName: sample("S"), address: sample("A"), email: sample("e@example.com"), phone: sample("0") });
    expect(bare).toEqual({ "@context": "https://schema.org", "@type": "Organization", name: "Lylac-One", url: "https://x.example" });
    const full = organizationData("https://x.example", { legalName: real("L Pvt Ltd"), address: real("Road 1"), email: real("a@b.in"), phone: real("+91 98765 43210") });
    expect(full).toMatchObject({ legalName: "L Pvt Ltd", email: "a@b.in", telephone: "+91 98765 43210", address: { streetAddress: "Road 1" } });
    expect(JSON.stringify(full)).not.toMatch(/rating/i);
  });
});
