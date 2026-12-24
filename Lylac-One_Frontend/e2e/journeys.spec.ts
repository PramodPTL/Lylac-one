import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

// Journeys (plan module 7.7): browse, search, cart, checkout and sign-in on two pharmacies.
// They run against e2e/stub-api/server.mjs, a stand-in backend with two stores, because CI has
// no Shopizer backend. The stand-in's data: City Care Pharmacy (/city-care, pays by cash on
// delivery) and Green Leaf Chemists (/green-leaf, pays at the pharmacy).

const CUSTOMER = { email: "asha@example.test", password: "Journey1pass" };

function failOnPageErrors(page: Page): string[] {
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));
  return errors;
}

async function addFromProductPage(page: Page, path: string, name: string) {
  await page.goto(path);
  await expect(page.getByRole("heading", { level: 1, name })).toBeVisible();
  await page.getByRole("button", { name: "Add to cart" }).click();
  await expect(page.getByText(`${name} added to cart`)).toBeVisible();
}

test("a shopper browses a pharmacy and opens a product", async ({ page }) => {
  const errors = failOnPageErrors(page);
  await page.goto("/city-care");
  await expect(page).toHaveTitle(/City Care Pharmacy/);
  await page.getByRole("button", { name: /Paracetamol 500 mg tablets/ }).filter({ visible: true }).first().click();
  await expect(page).toHaveURL(/\/city-care\/product\/paracetamol-500$/);
  await expect(page.getByRole("heading", { level: 1, name: "Paracetamol 500 mg tablets" })).toBeVisible();
  await expect(page.getByText("₹30", { exact: true }).first()).toBeVisible();
  expect(errors).toEqual([]);
});

test("each pharmacy shows only its own products", async ({ page }) => {
  await page.goto("/green-leaf");
  await expect(page.getByText("ORS sachets, pack of 10").filter({ visible: true }).first()).toBeVisible();
  await expect(page.getByText("Paracetamol 500 mg tablets")).toHaveCount(0);
});

test("a shopper searches one pharmacy", async ({ page }) => {
  await page.goto("/city-care/search?q=vitamin");
  await expect(page.getByRole("heading", { level: 1, name: 'Results for "vitamin"' })).toBeVisible();
  await expect(page.getByText("1 product at City Care Pharmacy")).toBeVisible();
  await expect(page.getByText("Vitamin C 1000 mg tablets").filter({ visible: true }).first()).toBeVisible();
  await expect(page.getByText("Paracetamol 500 mg tablets")).toHaveCount(0);

  // The header search shows matches as the shopper types.
  await page.getByRole("combobox", { name: "Search medicines at City Care Pharmacy" }).filter({ visible: true }).fill("para");
  await expect(page.getByText(/1 result for "para"/)).toBeVisible();
});

test("an unknown pharmacy address shows the not-found page", async ({ page }) => {
  const response = await page.goto("/no-such-pharmacy");
  expect(response?.status()).toBe(404);
});

test("a guest buys from two pharmacies and gets one order from each", async ({ page }) => {
  const errors = failOnPageErrors(page);
  await addFromProductPage(page, "/city-care/product/paracetamol-500", "Paracetamol 500 mg tablets");
  await addFromProductPage(page, "/green-leaf/product/ors-sachets", "ORS sachets, pack of 10");

  await page.goto("/green-leaf/cart");
  await expect(page.getByText("2 items from 2 pharmacies. Each pharmacy gets its own order.")).toBeVisible();
  await expect(page.getByText("Paracetamol 500 mg tablets").first()).toBeVisible();
  await expect(page.getByText("ORS sachets, pack of 10").first()).toBeVisible();
  await page.getByRole("link", { name: "Go to checkout" }).click();

  await expect(page).toHaveURL(/\/green-leaf\/checkout$/);
  // Sending an empty form names the missing fields instead of placing an order.
  await page.getByRole("button", { name: "Place 2 orders" }).click();
  await expect(page.getByText("Enter your first name.")).toBeVisible();

  await page.getByLabel("Email", { exact: true }).fill(CUSTOMER.email);
  await page.getByLabel("First name", { exact: true }).fill("Asha");
  await page.getByLabel("Last name", { exact: true }).fill("Rao");
  await page.getByLabel("Phone", { exact: true }).fill("+91 98765 43210");
  await page.getByLabel("Delivery address", { exact: true }).fill("12 Lake View Road");
  await page.getByLabel("City", { exact: true }).fill("Pune");
  await page.getByLabel("PIN code", { exact: true }).fill("411001");
  // City Care prices its own delivery (ADR 0020); Green Leaf has no delivery settings.
  const getIt = page.getByRole("group", { name: "Get it from City Care Pharmacy" });
  await expect(getIt.getByRole("radio", { name: /Delivery/ })).toBeChecked();
  await expect(getIt.getByText("₹20.00, 30 to 60 min, free from ₹500.00")).toBeVisible();
  await expect(page.getByRole("group", { name: /Get it from Green Leaf/ })).toHaveCount(0);
  await expect(page.getByText("Total for 2 orders")).toBeVisible();
  await expect(page.getByText("₹95.00")).toBeVisible();
  await page.getByRole("button", { name: "Place 2 orders" }).click();

  await expect(page.getByText(/Order #\d+ for ₹50\.00\. You pay by cash on delivery\./)).toBeVisible();
  await expect(page.getByText(/Order #\d+ for ₹45\.00\. You pay at the pharmacy\./)).toBeVisible();
  await expect(page.getByText(`Each pharmacy sends its confirmation to ${CUSTOMER.email}.`)).toBeVisible();

  // Both carts are emptied once their orders are placed.
  await page.goto("/city-care/cart");
  await expect(page.getByText("Your cart is empty.")).toBeVisible();
  expect(errors).toEqual([]);
});

test("a customer signs in after a wrong password", async ({ page }) => {
  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill("not-the-password");
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Invalid email or password.")).toBeVisible();

  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();

  await page.goto("/?view=profile");
  // The name shows in the profile header (and again on the account home's profile card).
  await expect(page.getByText("Asha Rao").first()).toBeVisible();
});

test("a customer saves a delivery address for their next order", async ({ page }) => {
  const errors = failOnPageErrors(page);
  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();

  await page.goto("/?view=profile-sub&id=addresses");
  await expect(page.getByLabel("First name")).toHaveValue("Asha");
  await page.getByLabel("House, street and area").fill("");
  await page.getByRole("button", { name: "Save Address" }).click();
  await expect(page.getByText("Enter the delivery address.")).toBeVisible();

  await page.getByLabel("Phone").fill("9000000004");
  await page.getByLabel("House, street and area").fill("7 Lake View");
  await page.getByLabel("City").fill("Mysuru");
  await page.getByLabel("PIN code").fill("570001");
  await page.getByRole("button", { name: "Save Address" }).click();
  await expect(page.getByText("Your address is saved.")).toBeVisible();

  await page.reload();
  await expect(page.getByLabel("House, street and area")).toHaveValue("7 Lake View");
  await expect(page.getByLabel("City")).toHaveValue("Mysuru");
  expect(errors).toEqual([]);
});

test("a customer follows an order that is out for delivery", async ({ page }) => {
  const errors = failOnPageErrors(page);
  // The screen fades in; with reduced motion it shows at once, so axe reads the final colours.
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();

  await page.goto("/?view=tracking&id=4001&store=CITYCARE");
  const progress = page.getByRole("list", { name: "Progress" });
  await expect(progress).toBeVisible();
  await expect(progress.getByRole("listitem")).toHaveCount(4);
  await expect(progress.locator('[aria-current="step"]')).toContainText("Out for delivery");
  await expect(progress.getByRole("listitem").last()).toContainText("Delivered");

  // The order page passes the same WCAG 2.1 AA checks as the pages in axe.spec.ts.
  await page.waitForLoadState("networkidle");
  const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
  expect(results.violations.map((violation) => `${violation.id}: ${violation.nodes.map((node) => node.target.join(" ")).join(" | ")}`)).toEqual([]);
  expect(errors).toEqual([]);
});

test("recent shops stay apart for a guest and a signed-in customer", async ({ page }) => {
  const errors = failOnPageErrors(page);
  const recent = page.getByRole("region", { name: "Recently visited shops" });

  // Opening the home page records nothing.
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "Find a pharmacy near you" })).toBeVisible();
  await expect(recent).toHaveCount(0);

  await page.goto("/city-care/product/paracetamol-500");
  await expect(page.getByRole("heading", { level: 1, name: "Paracetamol 500 mg tablets" })).toBeVisible();
  await page.goto("/");
  await expect(recent.getByRole("button", { name: /City Care Pharmacy/ })).toBeVisible();

  // Signing in does not move the device's history into the account.
  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();
  await page.goto("/?view=recent-shops");
  await expect(page.getByText("No shops visited yet.")).toBeVisible();

  const tracked = page.waitForResponse((response) => response.url().includes("/shop-history/interactions"));
  await page.goto("/green-leaf/product/ors-sachets");
  await tracked;
  await page.goto("/?view=recent-shops");
  await expect(page.getByRole("button", { name: /Green Leaf Chemists/ })).toBeVisible();
  await expect(page.getByRole("button", { name: /City Care Pharmacy/ })).toHaveCount(0);

  // After signing out only the device's history shows.
  await page.goto("/?view=profile");
  await page.getByRole("button", { name: "Logout" }).click();
  await expect(page).toHaveURL(/\/$/);
  await expect(recent.getByRole("button", { name: /City Care Pharmacy/ })).toBeVisible();
  await expect(recent.getByRole("button", { name: /Green Leaf Chemists/ })).toHaveCount(0);
  expect(errors).toEqual([]);
});
