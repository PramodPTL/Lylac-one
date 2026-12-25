import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

// Storefront plan R3: offer codes. Off by default (ADR 0044): nothing about offers shows. With the
// switch on, the offers page lists the live codes with Copy, the cart applies a code, says why one
// is refused and removes it, and the saving shows in the cart, mini-cart and checkout.

const PARA = "Paracetamol 500 mg tablets";

async function offersOn(page: Page) {
  await page.route(/\/api\/v1\/storefront\/features/, (route) =>
    route.fulfill({ status: 200, contentType: "application/json", body: JSON.stringify({ offers: true, reviews: false, articles: false, analytics: false }) }),
  );
}

async function addPara(page: Page) {
  await page.goto("/city-care/product/paracetamol-500");
  await expect(page.getByRole("heading", { level: 1, name: PARA })).toBeVisible();
  const saved = page.waitForResponse((r) => ["POST", "PUT"].includes(r.request().method()) && /\/cart(\/|\?|$)/.test(r.url()) && r.ok());
  await page.getByRole("button", { name: "Add to cart" }).click();
  await saved;
}

test("with offers switched off, the cart has no code box and the offers page has nothing", async ({ page }) => {
  await addPara(page);
  await page.goto("/city-care/cart");
  await expect(page.getByRole("list", { name: "Items from City Care Pharmacy" })).toBeVisible();
  await expect(page.getByLabel("Offer code for City Care Pharmacy")).toHaveCount(0);
  await page.goto("/city-care/offers");
  await expect(page.getByText("City Care Pharmacy has no offers right now.")).toBeVisible();
  await expect(page.getByText("SAVE10")).toHaveCount(0);
});

test("with offers on, the page lists live codes and the cart applies, refuses and removes them", async ({ page }) => {
  await offersOn(page);
  await page.goto("/city-care/offers");
  const card = page.getByRole("article", { name: "Offer SAVE10" });
  await expect(card).toBeVisible();
  await expect(card.getByText("On orders of ₹100.00 or more")).toBeVisible();
  await expect(card.getByText("Not valid on prescription medicines.")).toBeVisible();
  await expect(card.getByRole("button", { name: "Copy code SAVE10" })).toBeVisible();

  await addPara(page);
  await page.goto("/city-care/cart");
  const box = page.getByLabel("Offer code for City Care Pharmacy");
  await box.fill("SAVE10");
  await page.getByRole("button", { name: "Apply", exact: true }).click();
  await expect(page.getByRole("alert").filter({ hasText: "more to use this offer" })).toBeVisible();

  await box.fill("NOPE99");
  await page.getByRole("button", { name: "Apply", exact: true }).click();
  await expect(page.getByRole("alert").filter({ hasText: "This code is not valid at this pharmacy." })).toBeVisible();

  await box.fill("flat30");
  await page.getByRole("button", { name: "Apply", exact: true }).click();
  const applied = page.getByRole("status", { name: "Offer on this cart" });
  await expect(applied).toContainText("FLAT30");
  await expect(applied).toContainText("saves you ₹30.00");
  await expect(page.getByText("Offer FLAT30")).toBeVisible();

  const axe = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
  expect(axe.violations).toEqual([]);

  await page.goto("/city-care/checkout");
  await expect(page.getByText(/Code FLAT30: you save ₹30\.00/)).toBeVisible();
  await page.goto("/city-care/cart");
  await page.getByRole("button", { name: "Remove code FLAT30" }).first().click();
  await expect(page.getByLabel("Offer code for City Care Pharmacy")).toBeVisible();
  await expect(page.getByText("Offer FLAT30")).toHaveCount(0);
});

test.describe("on a 360 px phone", () => {
  test.use({ viewport: { width: 360, height: 780 } });

  test("the offers page fits and passes axe", async ({ page }) => {
    await offersOn(page);
    await page.goto("/city-care/offers");
    await expect(page.getByRole("article", { name: "Offer SAVE10" })).toBeVisible();
    const width = await page.evaluate(() => document.documentElement.scrollWidth);
    expect(width).toBeLessThanOrEqual(360);
    const axe = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
    expect(axe.violations).toEqual([]);
  });
});
