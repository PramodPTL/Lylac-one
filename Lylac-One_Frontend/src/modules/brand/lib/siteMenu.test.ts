import { describe, expect, it } from "vitest";
import { BRAND_PAGES } from "./brandPaths";
import { footerGroups, menuGroups, stripLinks } from "./siteMenu";

const all = (ready: boolean) =>
  Object.fromEntries(Object.entries(BRAND_PAGES).map(([name, page]) => [name, { ...page, ready }])) as typeof BRAND_PAGES;
const hrefs = (groups: { links: { href: string }[] }[]) => groups.flatMap((group) => group.links.map((link) => link.href));

describe("site menus", () => {
  it("leave out pages that are not built, and groups left empty", () => {
    const pages = all(false);
    expect(stripLinks({ pages })).toEqual([]);
    expect(menuGroups({ pages }).map((group) => group.id)).toEqual(["shop", "pharmacies"]);
    expect(footerGroups({ pages }).map((group) => group.id)).toEqual(["customers"]);
    // what is left opens a screen that exists today
    for (const href of [...hrefs(menuGroups({ pages })), ...hrefs(footerGroups({ pages }))]) expect(href).toMatch(/^\/(\?view=|account\/)/);
  });

  it("show every group once the pages are built", () => {
    const pages = all(true);
    expect(stripLinks({ pages }).map((link) => link.href)).toEqual(["/for-pharmacies", "/help"]);
    expect(menuGroups({ pages }).map((group) => group.id)).toEqual(["shop", "pharmacies", "help"]);
    expect(footerGroups({ pages }).map((group) => group.id)).toEqual(["customers", "pharmacies", "company", "legal"]);
    expect(hrefs(menuGroups({ pages }))).toEqual(expect.arrayContaining(["/medicines", "/contact#status"]));
    expect(hrefs(footerGroups({ pages }))).toContain("/help/running-your-store");
    expect(hrefs(menuGroups({ pages }))).not.toContain("/?view=search");
  });

  it("link the health articles only while they are switched on", () => {
    expect(hrefs(menuGroups())).not.toContain("/health");
    expect(hrefs(footerGroups())).not.toContain("/health");
    expect(hrefs(menuGroups({ articles: true }))).toContain("/health");
    expect(hrefs(footerGroups({ articles: true }))).toContain("/health");
  });
});
