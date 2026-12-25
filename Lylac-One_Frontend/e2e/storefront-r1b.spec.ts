import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

// Storefront plan R1b: a store that arranged its home page gets its sections in its order; an
// unknown or switched-off section is skipped; the banner carousel moves by keyboard and does not
// play with reduced motion; "View all" categories has its own page.

// React reveals streamed content a moment after the page loads: until then the page sits in a hidden
// copy, and for an instant both copies can be in the page. Wait for the reveal before counting by id.
async function revealed(page: Page) {
  await page.waitForFunction(() => !document.querySelector("div[hidden][id^='S:']"));
}

test("an arranged home page follows the store's order and skips unknown sections", async ({ page }) => {
  await page.goto("/sunrise");
  await revealed(page);
  const carousel = page.getByRole("region", { name: /Sunrise Medicals offers and news/ });
  await expect(carousel).toBeVisible();
  const faq = page.getByRole("button", { name: "Do you deliver?" });
  const newest = page.getByRole("region", { name: "New arrivals" });
  await expect(faq).toBeVisible();
  await expect(newest).toBeVisible();
  await expect(page.locator("#contact")).toBeVisible();
  // the store chose contact only, and switched categories off
  await expect(page.locator("#about")).toHaveCount(0);
  await expect(page.getByRole("link", { name: /View all/ })).toHaveCount(0);

  const tops = await Promise.all(
    [carousel, faq, newest, page.locator("#contact")].map(async (locator) => (await locator.boundingBox())!.y),
  );
  expect([...tops].sort((a, b) => a - b)).toEqual(tops);

  await faq.click();
  await expect(page.getByText("Yes, within 5 km of the shop.")).toBeVisible();

  const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
  expect(results.violations).toEqual([]);
});

test("the banner carousel moves with the keyboard and names the slide", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/sunrise");
  const carousel = page.getByRole("region", { name: /Sunrise Medicals offers and news/ });
  // reduced motion: nothing plays, so the button offers to play
  await expect(carousel.getByRole("button", { name: "Play slides" })).toBeVisible();
  await carousel.getByRole("button", { name: "Next slide" }).focus();
  await page.keyboard.press("ArrowRight");
  await expect(carousel.getByRole("button", { name: "Slide 2 of 3: Vitamins and supplements" })).toHaveAttribute("aria-current", "true");
  await page.waitForTimeout(6500);
  await expect(carousel.getByRole("button", { name: "Slide 2 of 3: Vitamins and supplements" })).toHaveAttribute("aria-current", "true");
});

test("an arranged page has no sideways scroll on a 360 px phone", async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 800 });
  await page.goto("/sunrise");
  await expect(page.getByRole("button", { name: "Do you deliver?" })).toBeVisible();
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(overflow).toBeLessThanOrEqual(0);
});

test("all categories show with their product counts", async ({ page }) => {
  await page.goto("/city-care/categories");
  await expect(page.getByRole("heading", { name: "All categories" })).toBeVisible();
  // the header menu also lists the category since R2, so the card is looked for in the page body
  const pain = page.getByRole("main").getByRole("link", { name: /Pain relief/ });
  await expect(pain).toHaveAttribute("href", "/city-care/category/110");
  await expect(pain).toContainText("3 products");
  const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
  expect(results.violations).toEqual([]);
});

test("a category page is titled with the category's own name", async ({ page }) => {
  await page.goto("/city-care/category/110");
  await expect(page).toHaveTitle(/Pain relief \| City Care Pharmacy/);
  await expect(page.locator('link[rel="canonical"]')).toHaveAttribute("href", /\/city-care\/category\/110$/);
});
