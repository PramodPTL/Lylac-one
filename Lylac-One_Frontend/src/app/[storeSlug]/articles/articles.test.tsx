import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";

// Library articles inside a pharmacy's pages (storefront plan R5): not found while switched off;
// with the switch on, links stay in the store and the canonical address is /health/<slug>.
vi.mock("next/headers", () => ({ cookies: async () => new Map() }));
vi.mock("next/navigation", () => ({ notFound: () => { throw new Error("NOT_FOUND"); } }));
const features = vi.hoisted(() => ({ articles: false }));
vi.mock("@/modules/offers/services/offers.service", () => ({
  getStorefrontFeatures: async () => ({ offers: false, reviews: false, articles: features.articles, analytics: false }),
}));
vi.mock("../storeLoader", () => ({
  loadStoreBySlug: async (slug: string) => (slug === "city-care" ? { name: "City Care Pharmacy", slug: "city-care", code: "CITYCARE" } : null),
  requestOrigin: async () => "https://shop.example.in",
}));
const card = { id: 7, slug: "storing-medicines", title: "Storing medicines", summary: "Where to keep them.",
  category: "Using medicines safely", readingMinutes: 3, canonicalPath: "/health/storing-medicines",
  reviewer: { name: "A Reviewer", qualification: "B.Pharm" } };
vi.mock("@/modules/articles/services/articles.service", () => ({
  listArticles: async () => ({ articles: [card], recordsTotal: 1, totalPages: 1 }),
  getArticle: async (slug: string) => (slug === "storing-medicines"
    ? { ...card, author: "Lylac-One editorial team", blocks: [{ type: "PARAGRAPH", text: "Keep them dry." }], related: [] }
    : null),
}));

import StoreArticlesPage from "./page";
import StoreArticlePage, { generateMetadata } from "./[articleSlug]/page";

const store = { params: Promise.resolve({ storeSlug: "city-care" }) };
const article = (articleSlug: string, storeSlug = "city-care") => ({ params: Promise.resolve({ storeSlug, articleSlug }) });

// Unmount what was rendered, so React has nothing left to do once the test file closes.
afterEach(() => {
  cleanup();
  features.articles = false;
});

describe("store article pages (storefront plan R5)", () => {
  it("are not found while articles are switched off", async () => {
    await expect(StoreArticlesPage(store)).rejects.toThrow("NOT_FOUND");
    await expect(StoreArticlePage(article("storing-medicines"))).rejects.toThrow("NOT_FOUND");
  });

  it("list and show library articles in the store, with /health as the canonical address", async () => {
    features.articles = true;
    render(await StoreArticlesPage(store));
    expect(screen.getByRole("link", { name: "Storing medicines" }).getAttribute("href")).toBe("/city-care/articles/storing-medicines");
    render(await StoreArticlePage(article("storing-medicines")));
    expect(screen.getByText("Keep them dry.")).toBeTruthy();
    expect(screen.getByRole("link", { name: "ask the pharmacist at City Care Pharmacy" }).getAttribute("href")).toBe("/city-care/about");
    expect((await generateMetadata(article("storing-medicines"))).alternates)
      .toEqual({ canonical: "https://shop.example.in/health/storing-medicines" });
    await expect(StoreArticlePage(article("a-draft"))).rejects.toThrow("NOT_FOUND");
    await expect(StoreArticlePage(article("storing-medicines", "no-such-store"))).rejects.toThrow("NOT_FOUND");
  });
});
