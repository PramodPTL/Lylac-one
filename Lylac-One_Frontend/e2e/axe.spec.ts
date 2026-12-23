import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

// Full accessibility scan with axe (approved by the owner on 2026-12-18). Each page is checked
// against the WCAG 2.1 A and AA rules, against the stand-in backend in e2e/stub-api. A failure
// lists each broken rule with the elements it found, so it can be fixed where it is.

const pages: { name: string; path: string; ready: RegExp | string }[] = [
  { name: "marketplace home", path: "/", ready: /pharmac/i },
  { name: "pharmacy home", path: "/city-care", ready: "City Care Pharmacy" },
  { name: "product page", path: "/city-care/product/paracetamol-500", ready: "Paracetamol 500 mg tablets" },
  { name: "pharmacy search", path: "/city-care/search?q=vitamin", ready: "Vitamin C 1000 mg tablets" },
  { name: "pharmacy category with filters", path: "/city-care/category/110?brand=302&inStock=true&sort=price_asc", ready: "Vitamin C 1000 mg tablets" },
  { name: "empty cart", path: "/city-care/cart", ready: /cart/i },
  { name: "sign-in form", path: "/?view=auth", ready: /sign in/i },
];

for (const { name, path, ready } of pages) {
  test(`the ${name} passes the WCAG 2.1 AA checks`, async ({ page }) => {
    // Screens fade in; with reduced motion they show at once, so axe reads the final colours.
    await page.emulateMedia({ reducedMotion: "reduce" });
    await page.goto(path);
    await page.waitForLoadState("networkidle");
    await expect(page.getByText(ready).first()).toBeVisible();
    const results = await new AxeBuilder({ page })
      .withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"])
      .analyze();
    const problems = results.violations.map(
      (violation) =>
        `${violation.id} (${violation.impact}): ${violation.help} -> ${violation.nodes
          .slice(0, 5)
          .map((node) => node.target.join(" "))
          .join(" | ")}${violation.nodes.length > 5 ? ` and ${violation.nodes.length - 5} more` : ""}`,
    );
    expect(problems).toEqual([]);
  });
}
