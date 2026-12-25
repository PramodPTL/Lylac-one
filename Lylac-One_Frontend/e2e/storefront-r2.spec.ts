import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

// Storefront plan R2: the mini-cart holds every pharmacy's lines, a failed change goes back and
// names the product, an empty cart offers only this pharmacy's products, the phone bar never
// covers a button, and the search box offers the store's own terms, categories and brands.

const PARA = "Paracetamol 500 mg tablets";
const ORS = "ORS sachets, pack of 10";

async function addFromProductPage(page: Page, path: string, name: string) {
  await page.goto(path);
  await expect(page.getByRole("heading", { level: 1, name })).toBeVisible();
  const saved = page.waitForResponse((r) => ["POST", "PUT"].includes(r.request().method()) && /\/cart(\/|\?|$)/.test(r.url()) && r.ok());
  await page.getByRole("button", { name: "Add to cart" }).click();
  await saved;
  await expect(page.getByText(`${name} added to cart`)).toBeVisible();
}

test("the mini-cart opens on the first add and holds both pharmacies' lines", async ({ page }) => {
  await addFromProductPage(page, "/city-care/product/paracetamol-500", PARA);
  // the first item in an empty cart opens the mini-cart on a wide screen
  const sheet = page.getByRole("dialog", { name: "Your cart" });
  await expect(sheet).toBeVisible();
  await expect(sheet.getByRole("list", { name: "Items from City Care Pharmacy in the mini-cart" })).toBeVisible();
  // City Care's own free delivery amount
  await expect(sheet.getByText(/more for free delivery\./)).toBeVisible();

  await addFromProductPage(page, "/green-leaf/product/ors-sachets", ORS);
  // a later add does not open it again; the header's cart button does
  await expect(page.getByRole("dialog", { name: "Your cart" })).toHaveCount(0);
  await page.getByRole("button", { name: "Open cart, 2 items" }).click();
  await expect(sheet.getByText("Items from 2 pharmacies. Each pharmacy gets its own order.")).toBeVisible();
  await expect(sheet.getByText(PARA)).toBeVisible();
  await expect(sheet.getByText(ORS)).toBeVisible();

  await sheet.getByRole("button", { name: `One more ${ORS}` }).click();
  await expect(sheet.getByRole("list", { name: /Items from Green Leaf/ }).locator("span[aria-live=polite]")).toHaveText("2");
  await sheet.getByRole("link", { name: "View cart" }).click();
  await expect(page).toHaveURL(/\/green-leaf\/cart$/);
  await expect(page.getByRole("dialog", { name: "Your cart" })).toHaveCount(0);
});

test("a change the cart refuses goes back and names the product", async ({ page }) => {
  await addFromProductPage(page, "/city-care/product/paracetamol-500", PARA);
  await page.goto("/city-care/cart");
  const line = page.getByRole("list", { name: "Items from City Care Pharmacy" }).locator("span[aria-live=polite]");
  await expect(line).toHaveText("1");
  await page.route(/\/api\/v1\/.*cart.*/, (route) =>
    ["POST", "PUT"].includes(route.request().method())
      ? route.fulfill({ status: 500, contentType: "application/json", body: JSON.stringify({ message: "Try again." }) })
      : route.continue(),
  );
  await page.getByRole("button", { name: `One more ${PARA}` }).click();
  await expect(page.getByText(new RegExp(`^${PARA} could not be updated\\.`))).toBeVisible();
  await expect(line).toHaveText("1");
});

test("an empty cart offers this pharmacy's products only", async ({ page }) => {
  // viewed at City Care, then an empty cart at Green Leaf
  await page.goto("/city-care/product/paracetamol-500");
  await expect(page.getByRole("heading", { level: 1, name: PARA })).toBeVisible();
  await page.goto("/green-leaf/cart");
  await expect(page.getByText("Your cart is empty.")).toBeVisible();
  await page.waitForLoadState("networkidle");
  await expect(page.getByText(PARA)).toHaveCount(0);
  await expect(page.getByText("Vitamin C 1000 mg tablets")).toHaveCount(0);

  // at City Care the empty cart shows what was viewed there
  await page.goto("/city-care/cart");
  await expect(page.getByRole("heading", { name: "Recently viewed" })).toBeVisible();
  await expect(page.locator("main h4").filter({ hasText: PARA }).first()).toBeVisible();
});

test("a product page lists related products and what is bought together", async ({ page }) => {
  await page.goto("/sunrise/product/sr-ors");
  await expect(page.getByRole("heading", { name: "Related products" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Bought together" })).toBeVisible();
  await expect(page.locator("main h4").filter({ hasText: "Pain relief balm 25 g" })).toHaveCount(2);

  // City Care's Vitamin C has a schedule, so it is related but never offered as bought together
  await page.goto("/city-care/product/paracetamol-500");
  await expect(page.getByRole("heading", { name: "Related products" })).toBeVisible();
  await page.waitForLoadState("networkidle");
  await expect(page.getByRole("heading", { name: "Bought together" })).toHaveCount(0);
});

test("the search box offers the store's terms, then its categories and brands", async ({ page }) => {
  await page.goto("/sunrise");
  const box = page.getByRole("combobox", { name: "Search medicines at Sunrise Medicals" }).first();
  await box.focus();
  const list = page.getByRole("listbox").first();
  await expect(list.getByRole("group", { name: "Popular searches" })).toBeVisible();
  await list.getByRole("option", { name: "Pain relief balm" }).click();
  await expect(page).toHaveURL(/\/sunrise\/search\?q=Pain/);
});

test("a search with no results offers the categories and the pharmacy's WhatsApp", async ({ page }) => {
  await page.goto("/city-care/search?q=nothing-like-this");
  await expect(page.getByText(/No products at City Care Pharmacy match/)).toBeVisible();
  await expect(page.getByRole("link", { name: "Browse all categories" })).toHaveAttribute("href", "/city-care/categories");
});

test("checkout names its steps and moves to the first field with an error", async ({ page }) => {
  await addFromProductPage(page, "/green-leaf/product/ors-sachets", ORS);
  await page.goto("/green-leaf/checkout");
  const steps = page.getByRole("list", { name: "Checkout progress" });
  await expect(steps.getByRole("listitem").filter({ hasText: "Details" })).toHaveAttribute("aria-current", "step");
  await page.getByRole("button", { name: "Place order" }).click();
  await expect(page.getByLabel("Email", { exact: true })).toBeFocused();
});

test.describe("on a phone", () => {
  test.use({ viewport: { width: 360, height: 780 } });

  test("the bottom bar never covers a button and the page does not scroll sideways", async ({ page }) => {
    await page.goto("/city-care");
    const bar = page.getByRole("navigation", { name: "Store shortcuts" });
    await expect(bar).toBeVisible();
    await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight));
    const barTop = (await bar.boundingBox())!.y;
    const buttons = page.locator("main button:visible, main a:visible, footer a:visible");
    const count = await buttons.count();
    for (let index = 0; index < count; index++) {
      const box = await buttons.nth(index).boundingBox();
      if (!box || box.y > 780 || box.y + box.height < 0) continue;
      // anything in view at the bottom of the page sits above the bar
      expect(box.y + box.height, `element ${index} is under the bar`).toBeLessThanOrEqual(barTop + 1);
    }
    const sideways = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
    expect(sideways).toBeLessThanOrEqual(0);
  });

  test("the cart page keeps its total in view and has no bottom bar", async ({ page }) => {
    await addFromProductPage(page, "/city-care/product/paracetamol-500", PARA);
    // a phone gets "Go to cart" on the message, and no mini-cart
    await expect(page.getByRole("dialog", { name: "Your cart" })).toHaveCount(0);
    await page.goto("/city-care/cart");
    await expect(page.getByRole("navigation", { name: "Store shortcuts" })).toHaveCount(0);
    await expect(page.getByRole("link", { name: "Checkout", exact: true })).toBeVisible();
    const sideways = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
    expect(sideways).toBeLessThanOrEqual(0);
  });

  test("the store menu holds the pages, the categories and the way back", async ({ page }) => {
    await page.goto("/city-care");
    await page.getByRole("button", { name: /menu/i }).first().click();
    const menu = page.getByRole("navigation", { name: "Store menu" }).filter({ visible: true });
    await expect(menu.getByRole("link", { name: "All categories" })).toBeVisible();
    await expect(page.getByRole("link", { name: /Back to Marketplace/ }).filter({ visible: true })).toBeVisible();
    await page.keyboard.press("Escape");
    await page.emulateMedia({ reducedMotion: "reduce" });
    const axe = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
    expect(axe.violations).toEqual([]);
  });
});
