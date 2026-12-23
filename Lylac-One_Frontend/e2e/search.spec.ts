import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

// Customer frontend Phase 1, 1.1: the store header's search box with suggestions from the
// store's autocomplete, keyboard choice and recent searches kept per store on this device.
// Run against e2e/stub-api/server.mjs.

const headerSearch = (page: import("@playwright/test").Page) =>
  page.getByRole("combobox", { name: "Search medicines at City Care Pharmacy" }).filter({ visible: true });

test("suggestions appear as the shopper types and the keyboard picks one", async ({ page }) => {
  await page.goto("/city-care");
  const box = headerSearch(page);
  await box.click();
  await box.pressSequentially("vit");
  const suggestion = page.getByRole("option", { name: "Vitamin C 1000 mg tablets" }).filter({ visible: true });
  await expect(suggestion).toBeVisible();
  // Matching products still show under the header as before.
  await expect(page.getByText(/1 result for "vit"/)).toBeVisible();
  // Only this store's products are suggested.
  await expect(page.getByRole("option", { name: /ORS|Cough/ })).toHaveCount(0);

  await box.press("ArrowDown");
  await expect(box).toHaveAttribute("aria-activedescendant", /suggestion-0$/);
  await box.press("Enter");
  await expect(page).toHaveURL(/\/city-care\/search\?q=Vitamin(\+|%20)C(\+|%20)1000/);
  await expect(page.getByRole("heading", { level: 1, name: 'Results for "Vitamin C 1000 mg tablets"' })).toBeVisible();
});

test("Escape closes the suggestions and Enter searches for the typed text", async ({ page }) => {
  await page.goto("/city-care");
  const box = headerSearch(page);
  await box.click();
  await box.pressSequentially("para");
  await expect(page.getByRole("option", { name: "Paracetamol 500 mg tablets" }).filter({ visible: true })).toBeVisible();
  await box.press("Escape");
  await expect(box).toHaveAttribute("aria-expanded", "false");
  await box.press("Enter");
  await expect(page).toHaveURL(/\/city-care\/search\?q=para$/);
});

test("recent searches stay with the store they were made at", async ({ page }) => {
  await page.goto("/city-care");
  let box = headerSearch(page);
  await box.click();
  await box.pressSequentially("zinc");
  await box.press("Enter");
  await expect(page).toHaveURL(/q=zinc/);

  await page.goto("/city-care");
  box = headerSearch(page);
  await box.click();
  const recent = page.getByRole("group", { name: "Recent searches" }).filter({ visible: true });
  await expect(recent.getByRole("option", { name: "zinc" })).toBeVisible();

  // The open list passes the same WCAG 2.1 AA checks as the other pages.
  await page.waitForLoadState("networkidle");
  const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
  expect(results.violations.map((violation) => `${violation.id}: ${violation.nodes.map((node) => node.target.join(" ")).join(" | ")}`)).toEqual([]);

  await page.goto("/green-leaf");
  const other = page.getByRole("combobox", { name: "Search medicines at Green Leaf Chemists" }).filter({ visible: true });
  await other.click();
  await expect(page.getByRole("group", { name: "Recent searches" })).toHaveCount(0);
});

test.describe("on a phone", () => {
  test.use({ viewport: { width: 360, height: 740 } });

  test("the suggestions fit the screen", async ({ page }) => {
    await page.goto("/city-care");
    const box = headerSearch(page);
    await box.click();
    await box.pressSequentially("tab");
    await expect(page.getByRole("option", { name: "Paracetamol 500 mg tablets" }).filter({ visible: true })).toBeVisible();
    const width = await page.evaluate(() => document.documentElement.scrollWidth);
    expect(width).toBeLessThanOrEqual(360);
  });
});
