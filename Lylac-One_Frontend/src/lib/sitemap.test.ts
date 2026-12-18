import { describe, expect, it } from "vitest";
import { robotsTxt, siteOrigin, sitemapIndex, urlset } from "./sitemap";

describe("sitemaps", () => {
  it("lists each path once with the site's origin", () => {
    const xml = urlset("https://shop.example", [
      { path: "/city-care", changeFrequency: "daily", priority: 1 },
      { path: "/city-care/product/a&b" },
      { path: "/city-care" },
    ]);
    expect(xml).toContain("<loc>https://shop.example/city-care</loc><changefreq>daily</changefreq><priority>1.0</priority>");
    expect(xml).toContain("<loc>https://shop.example/city-care/product/a&amp;b</loc>");
    expect(xml.match(/<url>/g)).toHaveLength(2);
    expect(xml.startsWith('<?xml version="1.0" encoding="UTF-8"?>')).toBe(true);
  });

  it("indexes the stores' sitemaps", () => {
    const xml = sitemapIndex("https://shop.example", ["/a/sitemap.xml", "/b/sitemap.xml", "/a/sitemap.xml"]);
    expect(xml.match(/<sitemap>/g)).toHaveLength(2);
    expect(xml).toContain("<loc>https://shop.example/b/sitemap.xml</loc>");
  });

  it("keeps carts, checkouts and accounts out and points to the sitemap", () => {
    const text = robotsTxt("https://shop.example");
    expect(text).toContain("Disallow: /*/checkout");
    expect(text).toContain("Disallow: /customer");
    expect(text).toContain("Sitemap: https://shop.example/sitemap.xml");
  });

  it("prefers the configured site address over the request's", () => {
    expect(siteOrigin("http://10.0.0.5:3000/sitemap.xml", "https://shop.example/")).toBe("https://shop.example");
    expect(siteOrigin("https://shop.example/a/sitemap.xml", undefined)).toBe("https://shop.example");
  });
});
