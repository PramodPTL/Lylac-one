import { describe, expect, it } from "vitest";
import { checkPublicContent, findUnfinishedContent, isPublicSite } from "./publicContent";

describe("public builds", () => {
  it("are the ones with a public address", () => {
    for (const url of [undefined, "", " ", "http://localhost:3000", "http://shop.localhost", "http://127.0.0.1:3100", "http://[::1]:3000"]) {
      expect(isPublicSite({ NEXT_PUBLIC_SITE_URL: url })).toBe(false);
    }
    for (const url of ["https://lylac-one.example", "http://192.168.1.5:3000", "lylac-one.example"]) {
      expect(isPublicSite({ NEXT_PUBLIC_SITE_URL: url })).toBe(true);
    }
  });

  it("stop while a sample value is left, and name it", () => {
    const facts = { phone: { value: "+91 00000 00000", sample: true }, email: { value: "a@b.in", sample: false } };
    const unfinished = findUnfinishedContent(facts, []);
    expect(unfinished).toEqual([expect.stringContaining("company.phone")]);
    expect(() => checkPublicContent({ NEXT_PUBLIC_SITE_URL: "https://lylac-one.example" }, unfinished)).toThrow(/company\.phone/);
  });

  it("stop while a legal text is not reviewed", () => {
    const draft = { slug: "terms", title: "Terms", summary: "", reviewed: false, updated: "2026-12-31", sections: [] };
    expect(findUnfinishedContent({}, [draft])).toEqual([expect.stringContaining("/legal/terms")]);
    expect(findUnfinishedContent({}, [{ ...draft, reviewed: true }])).toEqual([]);
  });

  it("stop while example plans are published", () => {
    expect(findUnfinishedContent({}, [], true)).toEqual([expect.stringContaining("/for-pharmacies/pricing")]);
    expect(findUnfinishedContent({}, [])).toEqual([]);
  });

  it("pass once everything is real, and never stop a local build", () => {
    expect(() => checkPublicContent({ NEXT_PUBLIC_SITE_URL: "https://lylac-one.example" }, [])).not.toThrow();
    expect(() => checkPublicContent({}, ["something"])).not.toThrow();
  });
});
