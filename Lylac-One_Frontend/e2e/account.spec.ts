import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

// Customer frontend Phase 3a: the account home with orders, saved products, the delivery address
// and the profile, against e2e/stub-api/server.mjs (24 orders at two pharmacies).

const CUSTOMER = { email: "asha@example.test", password: "Journey1pass" };

test("the account home shows the customer's orders, wishlist, address and profile", async ({ page }) => {
  await page.goto("/city-care/product/paracetamol-500");
  await page.getByRole("button", { name: "Wishlist", exact: true }).click();
  await expect(page.getByRole("button", { name: "In wishlist" })).toBeVisible();

  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();

  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/?view=profile");
  const account = page.getByLabel("Your account");
  await expect(account.getByText("24 orders in all")).toBeVisible();
  await expect(account.getByRole("button", { name: /#4001/ })).toBeVisible();
  await expect(account.getByRole("button", { name: /#3999/ })).toBeVisible();
  await expect(account.getByRole("button", { name: /#3998/ })).toHaveCount(0);
  // signing in moved the device wishlist to the account (ADR 0042)
  await expect(account.getByText("1 saved product on your account")).toBeVisible();
  await expect(account.getByText("Paracetamol 500 mg tablets")).toBeVisible();
  await expect(account.getByRole("heading", { name: "Delivery address" })).toBeVisible();
  await expect(account.getByText(CUSTOMER.email)).toBeVisible();

  await page.waitForLoadState("networkidle");
  const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
  expect(results.violations.map((violation) => `${violation.id}: ${violation.nodes.map((node) => node.target.join(" ")).join(" | ")}`)).toEqual([]);

  await account.getByRole("button", { name: /#4001/ }).click();
  await expect(page).toHaveURL(/\/account\/orders\/4001\?store=CITYCARE$/);
});

test("signed out, the account home asks the visitor to sign in", async ({ page }) => {
  await page.goto("/?view=profile");
  await expect(page.getByText("Sign in to see your orders, saved products and address.")).toBeVisible();
  await expect(page.getByLabel("Your account")).toHaveCount(0);
});
