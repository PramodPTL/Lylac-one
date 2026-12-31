import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

// The admin's seven themes on the brand pages, the shopping screens and a pharmacy's pages
// (storefront themes plan, docs/storefront-themes/plan.md, phase 4).

const THEMES = ["midnight", "lilac", "mint", "navy", "sand", "contrast"] as const;
const DARK = new Set(["midnight", "navy"]);

const saveTheme = (page: Page, theme: string) =>
  page.addInitScript((value) => window.localStorage.setItem("lylac-theme", JSON.stringify(value)), theme);

test("a theme picked on a brand page is shown at once, kept after a reload and used on a pharmacy's pages", async ({ page }) => {
  await page.goto("/about");
  await page.getByRole("banner").getByRole("button", { name: "Theme: Light" }).click();
  const menu = page.getByRole("menu", { name: "Theme" });
  await expect(menu.getByRole("menuitemradio")).toHaveText(["Light", "Midnight", "Lilac", "Mint", "Navy", "Sand", "High contrast", "System"]);
  await menu.getByRole("menuitemradio", { name: "Sand" }).click();
  await expect(page.locator("html")).toHaveAttribute("data-theme", "sand");
  await expect(page.locator("body")).toHaveCSS("background-color", "rgb(246, 240, 229)");

  await page.reload();
  await expect(page.locator("html")).toHaveAttribute("data-theme", "sand");
  await expect(page.getByRole("banner").getByRole("button", { name: "Theme: Sand" })).toBeVisible();

  await page.goto("/city-care");
  await expect(page.getByText("City Care Pharmacy").first()).toBeVisible();
  await expect(page.locator(".storefront-theme")).toHaveCSS("background-color", "rgb(246, 240, 229)");
  await page.getByRole("button", { name: "Theme: Sand" }).click();
  await page.getByRole("menuitemradio", { name: "Navy" }).click();
  await expect(page.locator("html")).toHaveAttribute("data-theme", "navy");
  await expect(page.locator("html")).toHaveClass(/dark/);
  await expect(page.locator(".storefront-theme")).toHaveCSS("background-color", "rgb(15, 26, 43)");
});

test("the saved theme is on the page before it first shows", async ({ page }) => {
  await saveTheme(page, "lilac");
  // the attribute is read when the HTML has been parsed, before any of the page's scripts run
  await page.goto("/about", { waitUntil: "commit" });
  await page.waitForFunction(() => document.body !== null);
  expect(await page.evaluate(() => document.documentElement.getAttribute("data-theme"))).toBe("lilac");
});

test("an old dark choice shows Midnight, and a pharmacy keeps its own colours in Light", async ({ page }) => {
  await saveTheme(page, "dark");
  await page.goto("/city-care");
  await expect(page.locator("html")).toHaveAttribute("data-theme", "midnight");
  await page.evaluate(() => window.localStorage.setItem("lylac-theme", JSON.stringify("light")));
  await page.reload();
  await expect(page.locator(".storefront-theme")).toHaveCSS("background-color", "rgb(255, 255, 255)");
});

test("a phone picks a theme from the brand page's menu drawer", async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 800 });
  await page.goto("/about");
  await page.getByRole("button", { name: "Menu" }).click();
  await page.getByRole("radiogroup", { name: "Theme" }).getByRole("radio", { name: "High contrast" }).click();
  await expect(page.locator("html")).toHaveAttribute("data-theme", "contrast");
});

const pages: { name: string; path: string; ready: RegExp | string }[] = [
  { name: "about page", path: "/about", ready: /pharmacy knows you/i },
  { name: "page for pharmacies", path: "/for-pharmacies", ready: /request a demo/i },
  { name: "marketplace home", path: "/", ready: /pharmac/i },
  { name: "pharmacy home", path: "/city-care", ready: "City Care Pharmacy" },
  { name: "product page", path: "/city-care/product/paracetamol-500", ready: "Paracetamol 500 mg tablets" },
  { name: "empty cart", path: "/city-care/cart", ready: /cart/i },
];

for (const theme of THEMES) {
  for (const { name, path, ready } of pages) {
    test(`the ${name} passes the WCAG 2.1 AA checks in ${theme}`, async ({ page }) => {
      await page.emulateMedia({ reducedMotion: "reduce" });
      await saveTheme(page, theme);
      await page.goto(path);
      await page.waitForLoadState("networkidle");
      await expect(page.getByText(ready).first()).toBeVisible();
      await expect(page.locator("html")).toHaveAttribute("data-theme", theme);
      if (DARK.has(theme)) await expect(page.locator("html")).toHaveClass(/dark/);
      const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
      expect(results.violations.map((v) => `${v.id}: ${v.nodes.slice(0, 5).map((n) => n.target.join(" ")).join(" | ")}`)).toEqual([]);
    });
  }
}
