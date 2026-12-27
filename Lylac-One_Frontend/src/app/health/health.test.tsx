import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";

// The /health pages render on the server, so the end-to-end journeys cannot switch articles on
// for them; these tests cover both states (storefront plan R5, ADR 0044).
const nav = vi.hoisted(() => ({
  notFound: vi.fn(() => { throw new Error("NOT_FOUND"); }),
  redirect: vi.fn((to: string) => { throw new Error(`REDIRECT ${to}`); }),
}));
vi.mock("next/navigation", () => nav);
vi.mock("next/headers", () => ({ headers: async () => new Map([["host", "localhost"]]), cookies: async () => new Map() }));
const features = vi.hoisted(() => ({ articles: false }));
vi.mock("@/modules/offers/services/offers.service", () => ({
  getStorefrontFeatures: async () => ({ offers: false, reviews: false, articles: features.articles, analytics: false }),
}));
const card = { id: 7, slug: "storing-medicines", title: "Storing medicines", summary: "Where to keep them.",
  category: "Using medicines safely", readingMinutes: 3, canonicalPath: "/health/storing-medicines",
  reviewer: { name: "A Reviewer", qualification: "B.Pharm" } };
const service = vi.hoisted(() => ({ listArticles: vi.fn(), getArticle: vi.fn() }));
vi.mock("@/modules/articles/services/articles.service", () => service);

import HealthPage, { generateMetadata as listMetadata } from "./page";
import HealthArticlePage, { generateMetadata } from "./[slug]/page";
import { GET as healthSitemap } from "./sitemap.xml/route";

const search = (value: Record<string, string> = {}) => ({ searchParams: Promise.resolve(value) });
const slug = (value: string) => ({ params: Promise.resolve({ slug: value }) });

afterEach(() => {
  cleanup();
  features.articles = false;
  vi.clearAllMocks();
});

describe("health pages with articles switched off", () => {
  it("are not found and ask nothing of the library", async () => {
    await expect(HealthPage(search())).rejects.toThrow("NOT_FOUND");
    await expect(HealthArticlePage(slug("storing-medicines"))).rejects.toThrow("NOT_FOUND");
    expect(await generateMetadata(slug("storing-medicines"))).toEqual({});
    expect(service.listArticles).not.toHaveBeenCalled();
    expect(service.getArticle).not.toHaveBeenCalled();
    const xml = await (await healthSitemap(new Request("http://localhost/health/sitemap.xml"))).text();
    expect(xml).not.toContain("<loc>");
  });
});

describe("health pages with articles switched on", () => {
  it("list published articles with their reviewer", async () => {
    features.articles = true;
    service.listArticles.mockResolvedValue({ articles: [card], recordsTotal: 1, totalPages: 1 });
    render(await HealthPage(search()));
    expect(screen.getByRole("heading", { level: 1, name: "Health articles" })).toBeTruthy();
    expect(screen.getByRole("link", { name: "Storing medicines" }).getAttribute("href")).toBe("/health/storing-medicines");
    expect(screen.getByText(/do not replace advice/)).toBeTruthy();
  });

  it("send a home-page link by id to the article's address", async () => {
    features.articles = true;
    service.listArticles.mockResolvedValue({ articles: [card], recordsTotal: 1, totalPages: 1 });
    await expect(HealthPage(search({ article: "7" }))).rejects.toThrow("REDIRECT /health/storing-medicines");
    service.listArticles.mockResolvedValue({ articles: [], recordsTotal: 0, totalPages: 0 });
    await expect(HealthPage(search({ article: "8" }))).rejects.toThrow("NOT_FOUND");
  });

  it("show a published article with its reviewer, dates and the advice note", async () => {
    features.articles = true;
    service.getArticle.mockResolvedValue({ ...card, author: "Lylac-One editorial team", publishedAt: "2026-03-03T10:00:00Z",
      reviewedAt: "2026-03-01T10:00:00Z", metaTitle: null, metaDescription: null,
      blocks: [{ type: "PARAGRAPH", text: "Keep them cool and dry." }], related: [] });
    render(await HealthArticlePage(slug("storing-medicines")));
    expect(screen.getByRole("heading", { level: 1, name: "Storing medicines" })).toBeTruthy();
    expect(screen.getByText(/A Reviewer, B.Pharm on 1 March 2026/)).toBeTruthy();
    expect(screen.getByText("Keep them cool and dry.")).toBeTruthy();
    expect(screen.getByText(/does not replace medical advice/)).toBeTruthy();
    expect((await generateMetadata(slug("storing-medicines"))).alternates).toEqual({ canonical: "http://localhost/health/storing-medicines" });
  });

  it("do not find a draft, and refuse an address that is not a slug without asking", async () => {
    features.articles = true;
    service.getArticle.mockResolvedValue(null);
    await expect(HealthArticlePage(slug("a-draft"))).rejects.toThrow("NOT_FOUND");
    service.getArticle.mockClear();
    await expect(HealthArticlePage(slug("Not%20A%20Slug"))).rejects.toThrow("NOT_FOUND");
    expect(service.getArticle).not.toHaveBeenCalled();
  });

  it("put published articles in the sitemap", async () => {
    features.articles = true;
    service.listArticles.mockResolvedValue({ articles: [card], recordsTotal: 1, totalPages: 1 });
    const xml = await (await healthSitemap(new Request("http://localhost/health/sitemap.xml"))).text();
    expect(xml).toContain("<loc>http://localhost/health/storing-medicines</loc>");
  });

  it("page the list by number from 1, each page with its own canonical address (ADR 0050)", async () => {
    features.articles = true;
    service.listArticles.mockResolvedValue({ articles: [card], recordsTotal: 30, totalPages: 3 });
    render(await HealthPage(search({ page: "2" })));
    expect(service.listArticles).toHaveBeenCalledWith({ page: 1, count: 12 });
    expect(screen.getByRole("link", { name: "Newer articles" }).getAttribute("href")).toBe("/health");
    expect(screen.getByRole("link", { name: "Older articles" }).getAttribute("href")).toBe("/health?page=3");
    expect(screen.getByRole("link", { name: "Page 1" }).getAttribute("href")).toBe("/health");
    expect((await listMetadata(search({ page: "2" }))).alternates).toEqual({ canonical: "http://localhost/health?page=2" });
    expect((await listMetadata(search({ page: "0" }))).alternates).toEqual({ canonical: "http://localhost/health" });
  });

  it("say when a page is past the end of the list", async () => {
    features.articles = true;
    service.listArticles.mockResolvedValue({ articles: [], recordsTotal: 30, totalPages: 3 });
    render(await HealthPage(search({ page: "9" })));
    expect(screen.getByText(/There is no page 9\./)).toBeTruthy();
    expect(screen.getByRole("link", { name: "First page" }).getAttribute("href")).toBe("/health");
  });
});
