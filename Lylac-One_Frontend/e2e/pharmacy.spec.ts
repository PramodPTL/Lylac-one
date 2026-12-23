import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

// Customer frontend Phase 6a: the store information page with licences, contact and the week's
// hours in India time (6.6 to 6.8), open-now on the store home (6.7), the medicine information as
// the pharmacy saved it (6.3) and "Buy again" from the customer's own orders here (6.5).

const CUSTOMER = { email: "asha@example.test", password: "Journey1pass" };

async function signIn(page: Page) {
  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();
}

test("the store information page shows contact, licences and the week's hours", async ({ page }) => {
  await page.goto("/city-care");
  await page.getByRole("link", { name: "Store information, hours and licences" }).click();
  await expect(page).toHaveURL(/\/city-care\/about$/);
  await expect(page).toHaveTitle(/About City Care Pharmacy/);
  await expect(page.getByRole("heading", { level: 1, name: "About City Care Pharmacy" })).toBeVisible();

  const hours = page.getByRole("region", { name: "Opening hours" });
  await expect(hours.getByRole("row", { name: "Monday 8 AM to 10 PM" })).toBeVisible();
  await expect(hours.getByRole("row", { name: /Sunday.* Closed/ })).toBeVisible();
  await expect(hours.getByText(/^(Open now, closes 10 PM|Closed, opens 8 AM.*)$/)).toBeVisible();

  const licences = page.getByRole("region", { name: "Licences" });
  await expect(licences.getByText("MH-PUN-20B-1234")).toBeVisible();
  await expect(licences.getByText("2028-03-31")).toBeVisible();
  const contact = page.getByRole("region", { name: "Contact the pharmacy" });
  await expect(contact.getByRole("link", { name: "Open in maps" })).toHaveAttribute("href", /maps\.google\.com/);

  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.setViewportSize({ width: 360, height: 800 });
  const axe = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
  expect(axe.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(" | ")}`)).toEqual([]);
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
});

test("a pharmacy without hours or licences shows no invented ones", async ({ page }) => {
  await page.goto("/green-leaf/about");
  await expect(page.getByRole("main").getByText("Green Leaf Chemists has not added opening hours yet.")).toBeVisible();
  await expect(page.getByRole("region", { name: "Licences" })).toHaveCount(0);
});

test("the product page says what the pharmacy saved about prescriptions, and nothing when it saved nothing", async ({ page }) => {
  await page.goto("/city-care/product/paracetamol-500");
  const info = page.getByRole("region", { name: "Medicine information" });
  await expect(info.getByText("Prescription needed")).toBeVisible();
  await expect(info.getByText("No", { exact: true })).toBeVisible();
  await expect(page.getByText("Ask City Care Pharmacy whether this medicine needs a prescription.")).toHaveCount(0);

  // Zinc has no saved pharmacy details: no claim either way, and it is out of stock.
  await page.goto("/city-care/product/zinc-50");
  await expect(page.getByText("Ask City Care Pharmacy whether this medicine needs a prescription.")).toBeVisible();
  await expect(page.getByText("Prescription needed")).toHaveCount(0);
  await expect(page.getByText("Out of stock").first()).toBeVisible();
});

test("signed in, the store home offers to buy again what the customer orders here", async ({ page }) => {
  await page.goto("/city-care");
  await expect(page.getByRole("heading", { name: "Buy again at City Care Pharmacy" })).toHaveCount(0);
  await signIn(page);
  await page.goto("/city-care");
  const row = page.getByRole("region", { name: "Buy again at City Care Pharmacy" });
  await expect(row.getByText("Paracetamol 500 mg tablets")).toBeVisible();
  await expect(row.getByText("Vitamin C 1000 mg tablets")).toBeVisible();
  await page.goto("/green-leaf");
  await expect(page.getByRole("region", { name: /Buy again/ })).toHaveCount(0);
});
