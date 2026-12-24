import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

// Customer frontend Phase 5a: the product page shows every real field and nothing invented
// (5.5, 5.8), the gallery works by keyboard (5.6), the brand card links to the brand's products
// (5.7), and comparison stays within one pharmacy (5.1, D17).

const PARA = "/city-care/product/paracetamol-500";

test("the product page shows medicine information, details, specifications and the brand", async ({ page }) => {
  await page.goto(PARA);
  await expect(page.getByRole("heading", { level: 1, name: "Paracetamol 500 mg tablets" })).toBeVisible();

  const info = page.getByRole("region", { name: "Medicine information" });
  await expect(info.getByText("Paracetamol IP 500 mg")).toBeVisible();
  await expect(info.getByText("Over the counter: Sold without a prescription.")).toBeVisible();
  const details = page.getByRole("region", { name: "Product details" });
  await expect(details.getByRole("listitem").filter({ hasText: "Gentle on the stomach" })).toBeVisible();
  await expect(details.getByText("Relieves pain and fever.")).toBeVisible();
  const specs = page.getByRole("region", { name: "Specifications" });
  await expect(specs.getByRole("row", { name: "Pack Strip of 10 tablets" })).toBeVisible();
  await expect(specs.getByRole("row", { name: "Size (L × W × H) 10 × 5 × 1 cm" })).toBeVisible();
  await expect(specs.getByRole("row", { name: "Weight 0.02 kg" })).toBeVisible();
  await expect(specs.getByRole("row", { name: "Form Tablet" })).toBeVisible();
  await expect(page.getByText("Dosage", { exact: true })).toHaveCount(0);
  await expect(page.getByText("Side effects", { exact: true })).toHaveCount(0);

  // Structured data for search engines, with the store's text escaped.
  const jsonLd = JSON.parse((await page.locator('script[type="application/ld+json"]').textContent()) ?? "{}");
  expect(jsonLd).toMatchObject({ "@type": "Product", name: "Paracetamol 500 mg tablets", offers: { price: "30.00" } });

  const brand = page.getByRole("region", { name: "About Acme Pharma" });
  await expect(brand.getByText("Acme Pharma makes everyday medicines in Pune.")).toBeVisible();
  await brand.getByRole("link", { name: "More from Acme Pharma" }).click();
  await expect(page).toHaveURL(/\/city-care\/search\?brand=301$/);
  await expect(page.getByRole("heading", { level: 1, name: "Products by brand at City Care Pharmacy" })).toBeVisible();
  await expect(page.getByText("Paracetamol 500 mg tablets").filter({ visible: true }).first()).toBeVisible();
});

test("the gallery moves by keyboard and opens a larger view", async ({ page }) => {
  await page.goto(PARA);
  const gallery = page.getByRole("group", { name: "Pictures of Paracetamol 500 mg tablets" });
  await expect(gallery.getByText("1 / 2")).toBeVisible();
  await gallery.focus();
  await page.keyboard.press("ArrowRight");
  await expect(gallery.getByText("2 / 2")).toBeVisible();
  await page.keyboard.press("ArrowRight");
  await expect(gallery.getByText("1 / 2")).toBeVisible();
  await page.getByRole("button", { name: "Enlarge picture" }).click();
  const dialog = page.getByRole("dialog", { name: "Paracetamol 500 mg tablets, picture 1 of 2" });
  await expect(dialog).toBeVisible();
  await page.keyboard.press("ArrowRight");
  await expect(page.getByRole("dialog", { name: "Paracetamol 500 mg tablets, picture 2 of 2" })).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);
});

test("comparison holds one pharmacy's products and shows where they differ", async ({ page }) => {
  await page.goto(PARA);
  await page.getByRole("button", { name: "Compare", exact: true }).click();
  await expect(page.getByText("1 product to compare.")).toBeVisible();
  await page.goto("/city-care/product/vitamin-c-1000");
  await page.getByRole("button", { name: "Compare", exact: true }).click();
  await expect(page.getByRole("button", { name: "In compare" })).toHaveAttribute("aria-pressed", "true");
  await page.getByRole("link", { name: "Compare now" }).click();

  await expect(page).toHaveURL(/\/city-care\/compare$/);
  const table = page.getByRole("table", { name: "Products from City Care Pharmacy compared" });
  await expect(table.getByRole("columnheader", { name: /Paracetamol 500 mg tablets/ })).toBeVisible();
  await expect(table.getByRole("columnheader", { name: /Vitamin C 1000 mg tablets/ })).toBeVisible();
  await expect(table.getByRole("row", { name: /^Price Differs ₹30 ₹120$/ })).toBeVisible();
  await expect(table.getByRole("row", { name: /^Drug schedule Differs Over the counter Schedule G$/ })).toBeVisible();
  // Both pharmacies' saved details say no prescription, as the product pages do.
  await expect(table.getByRole("row", { name: /^Prescription needed No No$/ })).toBeVisible();

  // The green success message has a known contrast problem (F2, outside this release), so the
  // check runs once it has gone.
  await expect(page.locator("[data-sonner-toast]")).toHaveCount(0, { timeout: 10_000 });
  await page.emulateMedia({ reducedMotion: "reduce" });
  const axe = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
  expect(axe.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(" | ")}`)).toEqual([]);

  await table.getByRole("button", { name: "Remove Vitamin C 1000 mg tablets from compare" }).click();
  await expect(table.getByRole("columnheader", { name: /Vitamin C 1000 mg tablets/ })).toHaveCount(0);

  // Another pharmacy's product does not join this comparison; a new one can be started.
  await page.goto("/green-leaf/product/ors-sachets");
  await page.getByRole("button", { name: "Compare", exact: true }).click();
  await expect(page.getByText("Your comparison holds products from another pharmacy.")).toBeVisible();
  await page.getByRole("button", { name: "Start a new one" }).click();
  await expect(page.getByText("1 product to compare.")).toBeVisible();
});
