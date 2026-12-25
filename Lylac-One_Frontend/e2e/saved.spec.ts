import { expect, test, type Page } from "@playwright/test";

// Customer frontend Phase 2a (ADR 0042): the wishlist and saved for later on the account when
// signed in, on the device for a guest, and the device lists moving to the account at sign-in.
// The stand-in API keeps one set of lists per signed-in session.

const CUSTOMER = { email: "asha@example.test", password: "Journey1pass" };

async function signIn(page: Page) {
  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();
}

test("a signed-in customer's wishlist is on the account, grouped by pharmacy, and adds to the cart", async ({ page }) => {
  await signIn(page);
  const saved = page.waitForResponse((r) => r.request().method() === "PUT" && /saved-products\/WISHLIST\/201/.test(r.url()));
  await page.goto("/green-leaf/product/ors-sachets");
  await page.getByRole("button", { name: "Wishlist", exact: true }).click();
  expect((await saved).status()).toBe(201);
  await expect(page.getByRole("button", { name: "In wishlist" })).toBeVisible();

  await page.goto("/?view=wishlist");
  const group = page.getByRole("region", { name: "Saved from Green Leaf Chemists" });
  await expect(group.getByText("ORS sachets, pack of 10")).toBeVisible();
  await page.reload();
  await expect(page.getByRole("region", { name: "Saved from Green Leaf Chemists" }).getByText("ORS sachets, pack of 10")).toBeVisible();

  const added = page.waitForResponse((r) => ["POST", "PUT"].includes(r.request().method()) && /\/api\/v1\/(auth\/)?cart/.test(r.url()) && r.ok());
  await page.getByRole("region", { name: "Saved from Green Leaf Chemists" }).getByRole("button", { name: "Add all to cart" }).click();
  await expect(page.getByText("1 added to your Green Leaf Chemists cart.")).toBeVisible();
  await added;
  await page.goto("/green-leaf/cart");
  await expect(page.getByRole("list", { name: /Items from Green Leaf/ }).getByText("ORS sachets, pack of 10")).toBeVisible();
});

test("a guest saves a cart line for later and moves it back, then signs in and keeps it on the account", async ({ page }) => {
  await page.goto("/city-care/product/vitamin-c-1000");
  await page.getByRole("button", { name: "Add to cart" }).click();
  await expect(page.getByText("Vitamin C 1000 mg tablets added to cart")).toBeVisible();
  await page.goto("/city-care/cart");
  await page.getByRole("button", { name: "One more Vitamin C 1000 mg tablets" }).click();
  await expect(page.getByRole("list", { name: /Items from City Care/ }).getByText("2", { exact: true })).toBeVisible();

  await page.getByRole("button", { name: "Save for later: Vitamin C 1000 mg tablets" }).click();
  await expect(page.getByText("Your cart is empty.")).toBeVisible();
  const later = page.getByRole("region", { name: /Saved for later/ });
  await expect(later.getByText("Vitamin C 1000 mg tablets")).toBeVisible();
  await expect(later.getByText("Quantity 2")).toBeVisible();

  await later.getByRole("button", { name: "Move Vitamin C 1000 mg tablets to cart" }).click();
  await expect(page.getByRole("list", { name: /Items from City Care/ }).getByText("Vitamin C 1000 mg tablets")).toBeVisible();
  await expect(page.getByRole("region", { name: /Saved for later/ })).toHaveCount(0);

  // put aside again, then sign in: the device list moves to the account (decision N2)
  await page.getByRole("button", { name: "Save for later: Vitamin C 1000 mg tablets" }).click();
  await expect(page.getByRole("region", { name: /Saved for later/ }).getByText("Quantity 2")).toBeVisible();
  const imported = page.waitForRequest((r) => r.method() === "POST" && /saved-products\/import/.test(r.url()));
  await signIn(page);
  expect((await imported).postDataJSON()).toMatchObject({ list: "SAVED_FOR_LATER", items: [{ productId: 102, storeCode: "CITYCARE", quantity: 2 }] });
  await page.goto("/city-care/cart");
  await expect(page.getByRole("region", { name: /Saved for later/ }).getByText("Quantity 2")).toBeVisible();
  expect(JSON.parse((await page.evaluate(() => localStorage.getItem("lylac-saved-for-later"))) ?? "[]")).toEqual([]);
});
