import { expect, test } from "@playwright/test";

// Customer frontend Phase 1 (release 1a): filters, sort and quick add on a pharmacy's list
// pages, against the stand-in backend (e2e/stub-api). City Care sells Paracetamol (Acme, ₹30),
// Vitamin C (VitaWell, ₹120) and Zinc (VitaWell, ₹80, out of stock).

const cards = (page: import("@playwright/test").Page) =>
  page.locator("main h4").filter({ visible: true });

test("filters by brand, price and stock, and the address keeps them", async ({ page }) => {
  await page.goto("/city-care/search?q=tablets");
  await expect(cards(page)).toHaveCount(3);

  await page.getByRole("combobox", { name: "Brand" }).filter({ visible: true }).selectOption({ label: "VitaWell" });
  await expect(page).toHaveURL(/brand=302/);
  await expect(cards(page)).toHaveCount(2);

  await page.getByLabel("Highest price").filter({ visible: true }).fill("100");
  await page.getByRole("button", { name: "Apply price" }).filter({ visible: true }).click();
  await expect(page).toHaveURL(/maxPrice=100/);
  await expect(cards(page)).toHaveText(["Zinc 50 mg tablets"]);

  // The box follows the address, so it shows ticked once the new list's address is in place.
  const inStock = page.getByRole("checkbox", { name: "In stock only" }).filter({ visible: true });
  await inStock.click();
  await expect(page).toHaveURL(/inStock=true/);
  await expect(inStock).toBeChecked();
  await expect(page.getByText(/No products at City Care Pharmacy match/)).toBeVisible();

  // a reload and the back button restore the list
  await page.reload();
  await expect(page.getByRole("button", { name: "Remove filter In stock" })).toBeVisible();
  await page.goBack();
  await expect(page).not.toHaveURL(/inStock=true/);
  await expect(cards(page)).toHaveText(["Zinc 50 mg tablets"]);

  await page.getByRole("button", { name: "Clear all" }).click();
  await expect(cards(page)).toHaveCount(3);
  await expect(page).not.toHaveURL(/brand=|maxPrice=/);
});

test("blocks an impossible price range before calling the API", async ({ page }) => {
  await page.goto("/city-care/search?q=tablets");
  await page.getByLabel("Lowest price").filter({ visible: true }).fill("200");
  await page.getByLabel("Highest price").filter({ visible: true }).fill("50");
  await expect(page.getByRole("alert").filter({ hasText: "lowest price" })).toBeVisible();
  await expect(page.getByRole("button", { name: "Apply price" }).filter({ visible: true })).toBeDisabled();
});

test("sorts the whole list by price both ways", async ({ page }) => {
  await page.goto("/city-care/category/110");
  await page.getByRole("combobox", { name: "Sort" }).selectOption("price_asc");
  await expect(page).toHaveURL(/sort=price_asc/);
  await expect(cards(page).first()).toHaveText("Paracetamol 500 mg tablets");
  await page.getByRole("combobox", { name: "Sort" }).selectOption("price_desc");
  await expect(cards(page).first()).toHaveText("Vitamin C 1000 mg tablets");
});

test("an out-of-stock product cannot be added from the list", async ({ page }) => {
  await page.goto("/city-care/search?q=zinc");
  await expect(cards(page)).toHaveText(["Zinc 50 mg tablets"]);
  await expect(page.getByRole("button", { name: "Out of stock" }).first()).toBeDisabled();
  await expect(page.getByRole("button", { name: "ADD" })).toHaveCount(0);
});

test.describe("on a phone", () => {
  test.use({ viewport: { width: 360, height: 780 } });

  test("the filters open in a sheet and the page does not scroll sideways", async ({ page }) => {
    await page.goto("/city-care/search?q=tablets");
    await page.getByRole("button", { name: "Filters" }).click();
    const sheet = page.getByRole("dialog", { name: "Filters" });
    await sheet.getByRole("combobox", { name: "Brand" }).selectOption({ label: "Acme Pharma" });
    await expect(page).toHaveURL(/brand=301/);
    await page.getByRole("button", { name: /Show 1 product/ }).click();
    await expect(cards(page)).toHaveText(["Paracetamol 500 mg tablets"]);
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
    expect(overflow).toBeLessThanOrEqual(0);
  });
});
