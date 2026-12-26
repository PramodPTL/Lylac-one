import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

// Storefront plan R5: Lylac-One's health article library. Off by default (ADR 0044): /health is not
// found, no menu link and no article section. With the switch on, a store's ARTICLES section shows
// the chosen published articles with their reviewer, and the menu links to the articles. The /health
// pages render on the server, which these journeys cannot switch on; their on state is covered by
// src/app/health/health.test.tsx and the walkthrough against the real backend.

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];
const ARTICLE = {
  id: 501, slug: "storing-medicines-at-home", title: "Storing medicines at home", summary: "Where to keep medicines so they keep working.",
  category: "Using medicines safely", cover: null, readingMinutes: 4, canonicalPath: "/health/storing-medicines-at-home",
  // journey data only: a stand-in, never shipped
  reviewer: { name: "Journey Reviewer", qualification: "Test qualification" }, publishedAt: "2026-12-01T10:00:00Z",
};

async function articlesOn(page: Page) {
  await page.route(/\/api\/v1\/storefront\/features/, (route) =>
    route.fulfill({ status: 200, contentType: "application/json", body: JSON.stringify({ offers: false, reviews: false, articles: true, analytics: false }) }),
  );
  await page.route(/\/api\/v1\/articles(\?|$)/, (route) =>
    route.fulfill({ status: 200, contentType: "application/json", body: JSON.stringify({ articles: [ARTICLE], recordsTotal: 1, totalPages: 1 }) }),
  );
}

test("with articles switched off, /health is not found and no store shows articles", async ({ page, request }) => {
  expect((await request.get("/health")).status()).toBe(404);
  expect((await request.get("/health/how-to-read-a-medicine-label")).status()).toBe(404);
  expect((await request.get("/city-care/articles")).status()).toBe(404);
  expect(await (await request.get("/sitemap.xml")).text()).not.toContain("/health/sitemap.xml");

  await page.goto("/sunrise");
  await expect(page.getByRole("heading", { name: "Questions" })).toBeVisible();
  await page.waitForLoadState("networkidle");
  await expect(page.getByRole("heading", { name: "Health reads" })).toHaveCount(0);

  await page.goto("/city-care");
  await expect(page.getByRole("navigation", { name: "Store menu" })).toBeVisible();
  await page.waitForLoadState("networkidle");
  await expect(page.getByRole("navigation", { name: "Store menu" }).getByRole("button", { name: "Articles", exact: true })).toHaveCount(0);
});

test("with articles on, the home section shows chosen articles and the menu links to the articles", async ({ page }) => {
  await articlesOn(page);
  await page.goto("/sunrise");
  const section = page.getByRole("region", { name: "Health reads" });
  await expect(section).toBeVisible();
  await expect(section.getByRole("link", { name: "Storing medicines at home" })).toHaveAttribute("href", "/sunrise/articles/storing-medicines-at-home");
  await expect(section.getByText(/Reviewed by Journey Reviewer, Test qualification/)).toBeVisible();
  await expect(section.getByRole("link", { name: "All articles" })).toHaveAttribute("href", "/sunrise/articles");
  const axe = await new AxeBuilder({ page }).withTags(WCAG).analyze();
  expect(axe.violations).toEqual([]);

  await page.goto("/city-care");
  const menu = page.getByRole("navigation", { name: "Store menu" });
  await expect(menu.getByRole("button", { name: "Articles", exact: true })).toBeVisible();
  await menu.getByRole("button", { name: "Articles", exact: true }).click();
  await expect(page).toHaveURL(/\/city-care\/articles$/);
});

test.describe("on a 360 px phone", () => {
  test.use({ viewport: { width: 360, height: 780 } });

  test("the article section fits and passes the accessibility checks", async ({ page }) => {
    await articlesOn(page);
    await page.goto("/sunrise");
    await expect(page.getByRole("region", { name: "Health reads" })).toBeVisible();
    const width = await page.evaluate(() => document.documentElement.scrollWidth);
    expect(width).toBeLessThanOrEqual(360);
    const axe = await new AxeBuilder({ page }).withTags(WCAG).analyze();
    expect(axe.violations).toEqual([]);
  });
});
