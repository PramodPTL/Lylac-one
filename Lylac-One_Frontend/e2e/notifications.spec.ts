import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

// Customer frontend Phase 5b: order updates from the customer's own orders (5.2, every status
// change, N1), the header bell's count of new updates (derived on the device, D10), and the
// promotional e-mail choices (5.4, D11: off by default, placeholder consent wording marked).

const CUSTOMER = { email: "asha@example.test", password: "Journey1pass" };

async function signIn(page: Page) {
  await page.goto("/?view=auth");
  await page.getByPlaceholder("you@email.com").fill(CUSTOMER.email);
  await page.getByPlaceholder("Enter password").fill(CUSTOMER.password);
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page.getByText("Welcome back!")).toBeVisible();
}

test("order updates list each status change, open the order, and the bell counts new ones", async ({ page }) => {
  await signIn(page);
  await page.goto("/");
  const bell = page.getByRole("button", { name: "Order updates, 6 new" }).filter({ visible: true }).first();
  await expect(bell).toBeVisible();
  await bell.click();

  const list = page.getByRole("list", { name: "Order updates" });
  await expect(list.getByRole("listitem")).toHaveCount(6);
  await expect(list.getByRole("button", { name: /Order 4001: Out for delivery New/ })).toBeVisible();
  await expect(list.getByRole("button", { name: /Order 3999: Delivered/ })).toContainText("Green Leaf Chemists");
  await expect(page.getByText("Prescription verified")).toHaveCount(0);

  await page.waitForLoadState("networkidle");
  await expect(page.locator("[data-sonner-toast]")).toHaveCount(0, { timeout: 10_000 });
  await page.emulateMedia({ reducedMotion: "reduce" });
  const axe = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
  expect(axe.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(" | ")}`)).toEqual([]);

  await list.getByRole("button", { name: /Order 4001: Out for delivery/ }).click();
  await expect(page).toHaveURL(/\/account\/orders\/4001/);

  // Seen once the screen was left: the bell shows no count now.
  await page.goto("/");
  await expect(page.getByRole("button", { name: "Order updates", exact: true }).filter({ visible: true }).first()).toBeVisible();
});

test("signed out, the order updates screen asks the visitor to sign in", async ({ page }) => {
  await page.goto("/?view=profile-sub&id=notifications");
  await expect(page.getByText("Sign in to see updates about your orders.")).toBeVisible();
});

test("promotional e-mail choices start off, show the placeholder wording and are saved", async ({ page }) => {
  await signIn(page);
  await page.goto("/?view=settings");
  await page.getByRole("button", { name: /Notification Preferences/ }).click();
  await expect(page.getByText("Placeholder wording, not yet approved", { exact: true })).toBeVisible();
  await expect(page.getByText("Order e-mails are always sent.", { exact: false })).toBeVisible();
  const platform = page.getByRole("switch", { name: /Lylac-One/ });
  const pharmacy = page.getByRole("switch", { name: /City Care Pharmacy/ });
  await expect(platform).toHaveAttribute("aria-checked", "false");
  await expect(pharmacy).toHaveAttribute("aria-checked", "false");
  await expect(page.getByRole("button", { name: "Save choices" })).toBeDisabled();

  await pharmacy.click();
  const saved = page.waitForResponse((r) => r.request().method() === "PUT" && /customer\/preferences/.test(r.url()));
  await page.getByRole("button", { name: "Save choices" }).click();
  const request = JSON.parse((await saved).request().postData() ?? "{}");
  expect(request).toEqual({
    consentTextVersion: "placeholder-2026-12",
    preferences: [
      { store: null, channel: "EMAIL", category: "PROMOTIONS", optedIn: false },
      { store: "CITYCARE", channel: "EMAIL", category: "PROMOTIONS", optedIn: true },
    ],
  });
  await expect(page.getByText("Your choices are saved.")).toBeVisible();
  await page.reload();
  await page.getByRole("button", { name: /Notification Preferences/ }).click().catch(() => undefined);
  await expect(page.getByRole("switch", { name: /City Care Pharmacy/ })).toHaveAttribute("aria-checked", "true");
});
