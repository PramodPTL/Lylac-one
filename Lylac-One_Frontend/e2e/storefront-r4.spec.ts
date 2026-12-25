import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

// Storefront plan R4: reviews from delivered orders. Off by default (ADR 0044): no reviews, no
// rating and no review form anywhere. With the switch on, the information page shows the rating
// and the reviews with the pharmacy's replies, a product page shows its verified reviews, and a
// delivered order asks how the pharmacy was and lets its products be reviewed.

const CUSTOMER = { email: "asha@example.test", password: "Journey1pass" };
const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];

async function reviewsOn(page: Page) {
  await page.route(/\/api\/v1\/storefront\/features/, (route) =>
    route.fulfill({ status: 200, contentType: "application/json", body: JSON.stringify({ offers: false, reviews: true, articles: false, analytics: false }) }),
  );
}

async function signIn(page: Page) {
  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();
}

test("with reviews switched off, no review, rating or review form shows", async ({ page }) => {
  await page.goto("/city-care/about");
  await expect(page.getByRole("heading", { name: "About City Care Pharmacy" })).toBeVisible();
  await page.waitForLoadState("networkidle");
  await expect(page.getByRole("heading", { name: /Reviews of/ })).toHaveCount(0);

  await page.goto("/city-care/product/paracetamol-500");
  await expect(page.getByRole("heading", { level: 1, name: "Paracetamol 500 mg tablets" })).toBeVisible();
  await page.waitForLoadState("networkidle");
  await expect(page.getByRole("heading", { name: "Reviews", exact: true })).toHaveCount(0);

  await signIn(page);
  await page.goto("/?view=tracking&id=4000&store=CITYCARE");
  await expect(page.getByText("Paracetamol 500 mg tablets").first()).toBeVisible();
  await page.waitForLoadState("networkidle");
  await expect(page.getByRole("heading", { name: /How was/ })).toHaveCount(0);
});

test("with reviews on, the pharmacy's page shows its rating, reviews and replies", async ({ page }) => {
  await reviewsOn(page);
  await page.goto("/city-care/about");
  const section = page.getByRole("region", { name: "Reviews of City Care Pharmacy" });
  await expect(section).toBeVisible();
  await expect(section.getByText("4.0 out of 5 from 3 reviews")).toBeVisible();
  await expect(section.getByText("Verified order").first()).toBeVisible();
  await expect(section.getByText("Reply from City Care Pharmacy")).toBeVisible();
  await expect(section.getByText("Thank you, Meena.")).toBeVisible();
  // signed out: no Report button
  await expect(section.getByRole("button", { name: "Report this review" })).toHaveCount(0);

  await page.goto("/city-care/product/paracetamol-500");
  const reviews = page.getByRole("region", { name: "Reviews" });
  await expect(reviews.getByText("Worked well for my fever.")).toBeVisible();
  await expect(reviews.getByText("Verified order")).toBeVisible();
});

test("with reviews on, a delivered order asks how the pharmacy was and its products can be reviewed", async ({ page }) => {
  await reviewsOn(page);
  await signIn(page);
  await page.goto("/?view=tracking&id=4000&store=CITYCARE");
  await expect(page.getByRole("heading", { name: "How was City Care Pharmacy?" })).toBeVisible();

  const stars = page.getByRole("group", { name: "Your rating for City Care Pharmacy" });
  await page.getByRole("button", { name: "Post review" }).first().click();
  await expect(page.getByRole("alert").filter({ hasText: "Choose from 1 to 5 stars." })).toBeVisible();
  await stars.locator("label", { hasText: "4 stars" }).click();
  await page.locator("#store-review-text").fill("See www.cheaper.test");
  await page.getByRole("button", { name: "Post review" }).first().click();
  await expect(page.getByText("Please leave out web addresses.")).toBeVisible();
  await page.locator("#store-review-text").fill("Kind staff and quick delivery");
  await page.getByRole("button", { name: "Post review" }).first().click();
  await expect(page.getByText("Kind staff and quick delivery")).toBeVisible();
  await expect(page.getByRole("button", { name: "Change review of City Care Pharmacy" })).toBeVisible();

  await page.getByRole("button", { name: "Review Paracetamol 500 mg tablets" }).click();
  await page.getByRole("group", { name: "Your rating for Paracetamol 500 mg tablets" }).locator("label", { hasText: "5 stars" }).click();
  await page.getByRole("button", { name: "Post review" }).click();
  await expect(page.getByRole("button", { name: "Delete review of Paracetamol 500 mg tablets" })).toBeVisible();
  await expect(page.getByText("Prescription medicines are not reviewed.")).toBeVisible();
});

test.describe("on a phone", () => {
  test.use({ viewport: { width: 360, height: 780 } });

  test("the review form and the reviews fit a phone and pass the accessibility check", async ({ page }) => {
    await reviewsOn(page);
    await signIn(page);
    await page.goto("/?view=tracking&id=4000&store=CITYCARE");
    await expect(page.getByRole("heading", { name: /How was City Care Pharmacy/ })).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
    await page.emulateMedia({ reducedMotion: "reduce" });
    const order = await new AxeBuilder({ page }).withTags(WCAG).analyze();
    expect(order.violations).toEqual([]);

    await page.goto("/city-care/about");
    await expect(page.getByRole("region", { name: "Reviews of City Care Pharmacy" })).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
    const about = await new AxeBuilder({ page }).withTags(WCAG).analyze();
    expect(about.violations).toEqual([]);
  });
});
