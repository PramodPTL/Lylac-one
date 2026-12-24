import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

// Customer frontend Phase 3b (ADR 0041): the address book and the checkout that sends an order to
// a saved address, against e2e/stub-api/server.mjs, which keeps one book per signed-in session.

const CUSTOMER = { email: "asha@example.test", password: "Journey1pass" };

async function signIn(page: Page) {
  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();
}

/** Adds an address on the address book screen; its id as the server answered it. */
async function addAddress(page: Page, fields: { label?: string; name?: string; street: string; pin: string; makeDefault?: boolean }): Promise<number> {
  await page.getByRole("button", { name: "Add address" }).click();
  if (fields.label) await page.getByText(fields.label, { exact: true }).click();
  if (fields.name) await page.getByLabel("Name for this address (optional)").fill(fields.name);
  await page.getByLabel("First name").fill("Asha");
  await page.getByLabel("Phone").fill("9000000004");
  await page.getByLabel("House, street and area").fill(fields.street);
  await page.getByLabel("City").fill("Mysuru");
  await page.getByLabel("PIN code").fill(fields.pin);
  if (fields.makeDefault) await page.getByLabel("Make this my default address").check();
  const created = page.waitForResponse((response) => response.request().method() === "POST" && /\/auth\/customer\/addresses/.test(response.url()));
  await page.getByRole("button", { name: "Add address" }).click();
  const id = (await (await created).json()).id as number;
  await expect(page.getByText("The address is added.").last()).toBeVisible();
  return id;
}

test("a customer keeps several addresses and picks the default", async ({ page }) => {
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));
  await signIn(page);
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/?view=profile-sub&id=addresses");
  await expect(page.getByText("You have no saved addresses yet.", { exact: false })).toBeVisible();

  // a wrong PIN code is named before anything is sent
  await page.getByRole("button", { name: "Add address" }).click();
  await expect(page.getByText("Your first address becomes your default address.")).toBeVisible();
  await page.getByLabel("PIN code").fill("5700");
  await page.getByRole("button", { name: "Add address" }).click();
  await expect(page.getByText("Enter a 6-digit PIN code.")).toBeVisible();
  await expect(page.getByText("Enter the house, street and area.")).toBeVisible();
  await page.getByRole("button", { name: "Cancel" }).click();

  await addAddress(page, { street: "7 Lake View", pin: "570001" });
  await addAddress(page, { label: "Other", name: "Mum's place", street: "9 Temple Road", pin: "570002" });
  const book = page.getByRole("region", { name: "Your addresses" });
  await expect(book.getByText("Default", { exact: true })).toHaveCount(1);
  await expect(book.getByText("Mum's place")).toBeVisible();

  await page.waitForLoadState("networkidle");
  // axe reads the screen once the "added" messages have gone (their colours are logged as F2 in
  // docs/customer-frontend/implementation-progress.md)
  await expect(page.getByText("The address is added.")).toHaveCount(0, { timeout: 10_000 });
  const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
  expect(results.violations.map((violation) => `${violation.id}: ${violation.nodes.map((node) => node.target.join(" ")).join(" | ")}`)).toEqual([]);

  await book.getByRole("button", { name: /Make default\s*Mum's place/ }).click();
  await expect(page.getByText("That is now your default address.")).toBeVisible();
  // the default comes first
  await expect(book.getByRole("listitem").first()).toContainText("Mum's place");
  await expect(book.getByRole("listitem").first()).toContainText("Default");

  await book.getByRole("button", { name: /Edit\s*Home/ }).click();
  await page.getByLabel("House, street and area").fill("8 Lake View");
  await page.getByRole("button", { name: "Save address" }).click();
  await expect(page.getByText("The address is saved.")).toBeVisible();
  await expect(book.getByText("8 Lake View")).toBeVisible();

  // deleting the default makes the other one the default
  await book.getByRole("button", { name: /Delete\s*Mum's place/ }).click();
  await page.getByRole("button", { name: "Delete address" }).click();
  await expect(page.getByText("The address is deleted.")).toBeVisible();
  await expect(book.getByRole("listitem")).toHaveCount(1);
  await expect(book.getByRole("listitem").first()).toContainText("Default");

  await page.reload();
  await expect(page.getByRole("region", { name: "Your addresses" }).getByText("8 Lake View")).toBeVisible();
  expect(errors).toEqual([]);
});

test("a signed-in checkout sends the order to the saved address the customer picks", async ({ page }) => {
  await signIn(page);
  await page.goto("/?view=profile-sub&id=addresses");
  await addAddress(page, { street: "1 Home Street", pin: "570001" });
  const workId = await addAddress(page, { label: "Work", street: "2 Office Park", pin: "570003" });

  await page.goto("/green-leaf/product/ors-sachets");
  await page.getByRole("button", { name: "Add to cart" }).click();
  await expect(page.getByText("ORS sachets, pack of 10 added to cart")).toBeVisible();
  await page.goto("/green-leaf/checkout");

  const deliverTo = page.getByRole("group", { name: "Deliver to" });
  await expect(deliverTo.getByRole("radio", { name: /Home \(default\)/ })).toBeChecked();
  // a saved address needs no typing
  await expect(page.getByLabel("Delivery address", { exact: true })).toHaveCount(0);
  await deliverTo.getByRole("radio", { name: /Work/ }).check();

  const sent = page.waitForRequest((request) => request.method() === "POST" && /\/auth\/cart\/[^/]+\/checkout/.test(request.url()));
  await page.getByRole("button", { name: "Place order" }).click();
  const body = (await sent).postDataJSON();
  await expect(page.getByText(/Order #\d+ for ₹45\.00\. You pay at the pharmacy\./)).toBeVisible();

  await page.goto("/?view=profile-sub&id=addresses");
  const book = page.getByRole("region", { name: "Your addresses" });
  await expect(book.getByRole("listitem")).toHaveCount(2);
  expect(body.deliveryAddressId).toBe(workId);
  // the default stays the default: choosing another address at checkout changes nothing in the book
  await expect(book.getByRole("listitem").first()).toContainText("1 Home Street");
});

test("a new address typed at checkout is added to the book", async ({ page }) => {
  await signIn(page);
  await page.goto("/green-leaf/product/ors-sachets");
  await page.getByRole("button", { name: "Add to cart" }).click();
  await expect(page.getByText("ORS sachets, pack of 10 added to cart")).toBeVisible();
  await page.goto("/green-leaf/checkout");
  await expect(page.getByText("This address is saved as your default address when you place the order.")).toBeVisible();
  await page.getByLabel("Last name", { exact: true }).fill("Rao");
  await page.getByLabel("Phone", { exact: true }).fill("9000000005");
  await page.getByLabel("Delivery address", { exact: true }).fill("5 New Lane");
  await page.getByLabel("City", { exact: true }).fill("Mysuru");
  await page.getByLabel("PIN code", { exact: true }).fill("570004");
  const sent = page.waitForRequest((request) => request.method() === "POST" && /\/auth\/cart\/[^/]+\/checkout/.test(request.url()));
  await page.getByRole("button", { name: "Place order" }).click();
  expect(typeof (await sent).postDataJSON().deliveryAddressId).toBe("number");
  await expect(page.getByText(/Order #\d+ for ₹45\.00/)).toBeVisible();

  await page.goto("/?view=profile-sub&id=addresses");
  const book = page.getByRole("region", { name: "Your addresses" });
  await expect(book.getByText("5 New Lane")).toBeVisible();
  await expect(book.getByText("Default", { exact: true })).toBeVisible();
});
