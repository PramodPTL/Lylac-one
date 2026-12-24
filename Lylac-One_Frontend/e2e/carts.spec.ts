import { expect, test, type Page } from "@playwright/test";

// Customer frontend Phase 2b (ADR 0042): a signed-in customer's carts belong to the account. A
// guest's cart is claimed at sign-in, survives sign-out on the server, shows on a second device,
// and a second device's guest cart for the same pharmacy is merged into it. The stand-in API keeps
// this customer's carts per account, so two browser contexts act as two devices.

const TRAVELLER = { email: "meera@example.test", password: "Journey1pass" };
const PARA = "Paracetamol 500 mg tablets";
const VITC = "Vitamin C 1000 mg tablets";

async function signIn(page: Page) {
  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(TRAVELLER.email);
  await page.getByPlaceholder("Enter password").fill(TRAVELLER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();
}

async function addFromProductPage(page: Page, path: string, name: string) {
  await page.goto(path);
  await expect(page.getByRole("heading", { level: 1, name })).toBeVisible();
  const saved = page.waitForResponse((r) => ["POST", "PUT"].includes(r.request().method()) && /\/cart(\/|\?|$)/.test(r.url()) && r.ok());
  await page.getByRole("button", { name: "Add to cart" }).click();
  await saved;
}

function quantity(page: Page, name: string) {
  return page
    .getByRole("list", { name: "Items from City Care Pharmacy" })
    .getByRole("listitem")
    .filter({ hasText: name })
    .locator("span[aria-live=polite]");
}

test("a cart follows the account across sign-out and devices, and a second device's cart is merged", async ({ browser }) => {
  // Device one: a guest cart, claimed at sign-in.
  const one = await browser.newContext();
  const first = await one.newPage();
  await addFromProductPage(first, "/city-care/product/paracetamol-500", PARA);
  const claimed = first.waitForResponse((r) => /\/api\/v1\/auth\/cart\/[^/]+\/claim/.test(r.url()));
  await signIn(first);
  expect((await claimed).status()).toBe(200);
  await first.goto("/city-care/cart");
  await expect(quantity(first, PARA)).toHaveText("1");

  // Signed out, the device holds no cart, but the account keeps it.
  await first.goto("/?view=profile");
  await first.getByRole("button", { name: /Logout/ }).click();
  await expect(first).toHaveURL(/\/$/);
  await first.goto("/city-care/cart");
  await expect(first.getByText("Your cart is empty.")).toBeVisible();

  // Device two: its own guest cart at the same pharmacy is merged into the account's at sign-in.
  const two = await browser.newContext();
  const second = await two.newPage();
  await addFromProductPage(second, "/city-care/product/paracetamol-500", PARA);
  await addFromProductPage(second, "/city-care/product/vitamin-c-1000", VITC);
  await signIn(second);
  await expect(second.getByText("Your cart now includes items saved on your account.")).toBeVisible();
  await second.goto("/city-care/cart");
  await expect(quantity(second, PARA)).toHaveText("2");
  await expect(quantity(second, VITC)).toHaveText("1");

  // Device one signs in again and sees the merged cart.
  await signIn(first);
  await first.goto("/city-care/cart");
  await expect(quantity(first, PARA)).toHaveText("2");
  await expect(quantity(first, VITC)).toHaveText("1");

  await one.close();
  await two.close();
});
