import { expect, test } from "@playwright/test";

// Storefront plan R0 (safety and honesty): reviews show only safe fields, no promo box or offer
// codes are shown while codes do not work, and the default menu has no dead links.

// Since R4, product reviews show only while the reviews switch is on (ADR 0044, 0046), so this
// journey switches them on; what a review shows is still the rating, the words and the first name.
test("a product review shows the rating, text and first name only", async ({ page }) => {
  await page.route(/\/api\/v1\/storefront\/features/, (route) =>
    route.fulfill({ status: 200, contentType: "application/json", body: JSON.stringify({ offers: false, reviews: true, articles: false, analytics: false }) }),
  );
  await page.goto("/city-care/product/paracetamol-500");
  const reviews = page.getByRole("heading", { level: 2, name: "Reviews" }).locator("..");
  await expect(reviews.getByText("Worked well for my fever.")).toBeVisible();
  await expect(reviews.getByText(/^Asha · /)).toBeVisible();
  await expect(reviews.getByRole("img", { name: "4 out of 5" })).toBeVisible();
  await expect(reviews.getByText(/@|Verma/)).toHaveCount(0);
});

test("the cart shows no promo code box while codes cannot work", async ({ page }) => {
  await page.goto("/city-care/product/paracetamol-500");
  const saved = page.waitForResponse((r) => ["POST", "PUT"].includes(r.request().method()) && /\/cart(\/|\?|$)/.test(r.url()) && r.ok());
  await page.getByRole("button", { name: "Add to cart" }).click();
  await saved;
  await page.goto("/city-care/cart");
  await expect(page.getByRole("list", { name: "Items from City Care Pharmacy" })).toBeVisible();
  await expect(page.getByPlaceholder("Promo code")).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Apply" })).toHaveCount(0);
});

test("the store menu has no Health Products link and no Offers link without offers", async ({ page }) => {
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.goto("/city-care");
  const menu = page.locator("nav").filter({ hasText: "Home" }).first();
  await expect(menu.getByText("Home", { exact: true })).toBeVisible();
  await expect(menu.getByText("Health Products")).toHaveCount(0);
  await expect(menu.getByText("Offers", { exact: true })).toHaveCount(0);
});
