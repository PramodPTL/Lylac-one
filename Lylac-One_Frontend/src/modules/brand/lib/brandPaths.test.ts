// @vitest-environment node
import { existsSync, readdirSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { RESERVED_STORE_SLUGS } from "@/lib/storeSlug";
import { BRAND_PAGES, brandPath } from "./brandPaths";

// Every page.tsx as its address, without route groups such as (brand); [name] stands for any one segment,
// and [[...name]] for none or more.
const routes = readdirSync("src/app", { recursive: true, encoding: "utf8" })
  .map((file) => file.replace(/\\/g, "/"))
  .filter((file) => file.endsWith("page.tsx") && !file.startsWith("[storeSlug]"))
  .map((file) => `/${file.split("/").slice(0, -1).filter((part) => !part.startsWith("(")).join("/")}`);

const hasPage = (path: string) =>
  routes.some((route) => new RegExp(`^${route.replace(/\/\[\[\.\.\.[^\]]+\]\]/g, "(?:/.*)?").replace(/\[\w+\]/g, "[^/]+")}$`).test(path));

describe("brand pages", () => {
  it("are linked only when the page exists", () => {
    expect(existsSync("src/app")).toBe(true);
    for (const [name, page] of Object.entries(BRAND_PAGES)) {
      const built = page.ready || "unpublished" in page;
      expect(hasPage(page.path), `${name} (${page.path})`).toBe(built);
      if ("unpublished" in page) expect(page.ready, name).toBe(false);
    }
  });

  it("use only reserved top-level words", () => {
    for (const { path } of Object.values(BRAND_PAGES)) {
      expect(RESERVED_STORE_SLUGS.has(path.split("/")[1]), path).toBe(true);
    }
  });

  it("have no address until they are ready", () => {
    const pages = { ...BRAND_PAGES, about: { path: "/about", ready: false }, help: { path: "/help", ready: true } };
    expect(brandPath("about", pages)).toBeNull();
    expect(brandPath("help", pages)).toBe("/help");
  });
});
