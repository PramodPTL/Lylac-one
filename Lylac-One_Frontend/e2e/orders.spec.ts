import { expect, test, type Page } from "@playwright/test";

// Customer frontend Phase 4a (order history, order detail, order again), run against
// e2e/stub-api/server.mjs. The stub holds 24 orders at two pharmacies, newest first.

const CUSTOMER = { email: "asha@example.test", password: "Journey1pass" };

async function signIn(page: Page) {
  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();
}

test("the order history pages through every order", async ({ page }) => {
  await signIn(page);
  await page.goto("/?view=orders");
  await expect(page.getByText("20 of 24 orders")).toBeVisible();
  await page.getByRole("button", { name: "Load more orders" }).click();
  await expect(page.getByText("24 of 24 orders")).toBeVisible();
  await expect(page.getByRole("button", { name: "Load more orders" })).toHaveCount(0);
  await expect(page.getByText("#3978")).toBeVisible();
});

test("the order history filters by status and pharmacy, and the address keeps them", async ({ page }) => {
  await signIn(page);
  await page.goto("/?view=orders");
  await expect(page.getByText("20 of 24 orders")).toBeVisible();

  const filters = page.getByRole("group", { name: "Filter orders" });
  await filters.getByRole("button", { name: "Active" }).click();
  await expect(page).toHaveURL(/status=active/);
  await expect(page.getByText("1 of 1 order")).toBeVisible();
  await expect(page.getByText("#4001")).toBeVisible();

  await filters.getByRole("button", { name: "Cancelled" }).click();
  await expect(page.getByText(/of 4 orders/)).toBeVisible();

  await filters.getByRole("button", { name: "All" }).click();
  await filters.getByLabel("Pharmacy").selectOption("GREENLEAF");
  await expect(page).toHaveURL(/pharmacy=GREENLEAF/);
  await expect(page.getByText("8 of 8 orders")).toBeVisible();

  // A reload keeps the filter, because it lives in the address.
  await page.reload();
  await expect(page.getByText("8 of 8 orders")).toBeVisible();
});

test("the order detail shows prices, the delivery method and how to reach the pharmacy", async ({ page }) => {
  await signIn(page);
  await page.goto("/?view=orders&status=active");
  await page.getByText("#4001").click();
  await expect(page).toHaveURL(/\/account\/orders\/4001/);
  await expect(page.getByText("Qty 2 × ₹25.00")).toBeVisible();
  await expect(page.getByRole("main").getByText("Delivery", { exact: true })).toBeVisible();
  await expect(page.getByRole("link", { name: /Call \+91 20 5550 1234/ })).toHaveAttribute("href", "tel:+912055501234");
  await expect(page.getByRole("link", { name: "Message on WhatsApp" })).toHaveAttribute("href", "https://wa.me/919822001234");
  await expect(page.getByRole("link", { name: "Visit the pharmacy's page" })).toHaveAttribute("href", "/city-care");
  await expect(page.getByRole("link", { name: "Report a problem" })).toHaveAttribute("href", /^\/contact\?topic=RETURN&order=4001&pharmacy=.+#ticket$/);
  await expect(page.getByRole("button", { name: "Print order summary" })).toBeVisible();
});

test("the customer downloads the invoice and, for a cancelled order, the credit note", async ({ page }) => {
  await signIn(page);
  await page.goto("/?view=tracking&id=4001&store=CITYCARE");
  const invoice = page.getByRole("button", { name: "Download tax invoice SI/2026-27/04001" });
  await expect(invoice).toBeVisible();
  const [file] = await Promise.all([page.waitForEvent("download"), invoice.click()]);
  expect(file.suggestedFilename()).toBe("invoice-SI-2026-27-04001.pdf");

  // A cancelled order that was invoiced offers both documents, labelled.
  await page.goto("/?view=tracking&id=3997&store=CITYCARE");
  await expect(page.getByText(/cancelled after it was invoiced/)).toBeVisible();
  const [note] = await Promise.all([
    page.waitForEvent("download"),
    page.getByRole("button", { name: "Download credit note CN/2026-27/03997" }).click(),
  ]);
  expect(note.suggestedFilename()).toBe("credit-note-CN-2026-27-03997.pdf");

  // A pharmacy that is not on the ERP issues no invoice online.
  await page.goto("/?view=tracking&id=3999&store=GREENLEAF");
  await expect(page.getByText("Green Leaf Chemists does not issue invoices online. Ask the pharmacy for a bill.")).toBeVisible();
  await expect(page.getByRole("button", { name: /Download tax invoice/ })).toHaveCount(0);
});

test("the customer cancels a placed order, and is told when the pharmacy already started", async ({ page }) => {
  await signIn(page);
  await page.goto("/?view=tracking&id=5001&store=CITYCARE");
  await expect(page.getByText("The invoice is issued when the pharmacy sends or hands over your order.")).toBeVisible();
  await page.getByRole("button", { name: "Cancel order" }).click();
  const sheet = page.getByRole("dialog");
  await expect(sheet.getByText(/will not prepare it/)).toBeVisible();
  await sheet.getByRole("radio", { name: "I changed my mind" }).check();
  await sheet.getByRole("button", { name: "Cancel this order" }).click();
  await expect(page.getByText("Cancelled by you")).toBeVisible();
  await expect(page.getByRole("button", { name: "Cancel order" })).toHaveCount(0);

  await page.goto("/?view=tracking&id=5002&store=CITYCARE");
  await page.getByRole("button", { name: "Cancel order" }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Cancel this order" }).click();
  await expect(page.getByRole("alert").filter({ hasText: "has already started this order" })).toBeVisible();
  await expect(page.getByRole("link", { name: "Call +91 20 5550 1234" }).first()).toBeVisible();
});
