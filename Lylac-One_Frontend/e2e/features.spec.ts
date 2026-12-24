import { expect, test, type Page } from "@playwright/test";

// Customer features added by docs/customer-frontend/FEATURE_EXPANSION_PLAN.md, run against
// e2e/stub-api/server.mjs, plus a check that the pharmacy's pages fit a phone screen.

const CUSTOMER = { email: "asha@example.test", password: "Journey1pass" };

async function signIn(page: Page) {
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();
}

test("a pharmacy home shows its featured and recently viewed products", async ({ page }) => {
  await page.goto("/city-care");
  await expect(page.getByRole("heading", { name: "Featured products" })).toBeVisible();

  await page.goto("/city-care/product/paracetamol-500");
  await expect(page.getByRole("heading", { level: 1, name: "Paracetamol 500 mg tablets" })).toBeVisible();
  await page.goto("/city-care");
  await expect(page.getByRole("heading", { name: /recently viewed/i })).toBeVisible();
});

test("a pharmacy home does not repeat its list and shows how to pay", async ({ page }) => {
  await page.goto("/city-care");
  // The one category holds the whole catalogue, so there is no second list of the same products.
  await expect(page.getByRole("heading", { name: "Pain relief" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Shop at City Care Pharmacy" })).toHaveCount(0);
  await expect(page.locator("#medicines")).toBeVisible();
  await expect(page.getByText("Payments: Cash on delivery")).toBeVisible();
});

test("signing in from checkout returns to checkout", async ({ page }) => {
  await page.goto("/city-care/product/paracetamol-500");
  await page.getByRole("button", { name: "Add to cart" }).click();
  await expect(page.getByText("Paracetamol 500 mg tablets added to cart")).toBeVisible();

  await page.goto("/city-care/checkout");
  await page.locator('a[href*="view=auth&next="]').click();
  await signIn(page);
  await expect(page).toHaveURL(/\/city-care\/checkout$/);
});

test("a customer orders the same items again", async ({ page }) => {
  await page.goto("/?view=auth");
  await signIn(page);
  await page.goto("/?view=tracking&id=4001&store=CITYCARE");
  await page.getByRole("button", { name: "Order these again" }).click();
  // The check sheet shows what changed since the order before anything goes into the cart.
  const sheet = page.getByRole("dialog");
  await expect(sheet.getByText("Was ₹25.00, now ₹30.00")).toBeVisible();
  await expect(sheet.getByText("Out of stock")).toBeVisible();
  await sheet.getByRole("button", { name: "Add 1 available item to cart" }).click();
  await expect(page).toHaveURL(/\/cart$/);
  await expect(page.getByText("Paracetamol 500 mg tablets").first()).toBeVisible();
  await expect(page.getByText("Zinc 50 mg tablets")).toHaveCount(0);
});

test.describe("on a phone screen", () => {
  test.use({ viewport: { width: 360, height: 740 } });

  test("a cart with an item and checkout fit the screen", async ({ page }) => {
    await page.goto("/city-care/product/paracetamol-500");
    await page.getByRole("button", { name: "Add to cart" }).click();
    await expect(page.getByText("Paracetamol 500 mg tablets added to cart")).toBeVisible();
    for (const path of ["/city-care/cart", "/city-care/checkout"]) {
      await page.goto(path);
      await page.waitForLoadState("networkidle");
      await expect(page.getByText("Paracetamol 500 mg tablets").first()).toBeVisible();
      await expect(page.getByRole("button", { name: /View cart/ })).toHaveCount(0);
      const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
      expect(overflow).toBeLessThanOrEqual(0);
    }
  });

  const paths = [
    "/",
    "/city-care",
    "/city-care/product/paracetamol-500",
    "/city-care/search?q=vitamin",
    "/city-care/cart",
    "/city-care/checkout",
  ];

  for (const path of paths) {
    test(`${path} has no sideways scrolling`, async ({ page }) => {
      await page.goto(path);
      await page.waitForLoadState("networkidle");
      const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
      expect(overflow).toBeLessThanOrEqual(0);
    });
  }
});

// The marketplace and sign-in pages name no pharmacy, so they must not ask for the default one (audit FE-13).
for (const path of ["/", "/?view=auth"]) {
  test(`${path} does not request the default store's details`, async ({ page }) => {
    const requested: string[] = [];
    page.on("request", (request) => requested.push(request.url()));
    await page.goto(path);
    await page.waitForLoadState("networkidle");
    expect(requested.filter((url) => url.includes("/merchant/store/DEFAULT/details"))).toEqual([]);
  });
}
