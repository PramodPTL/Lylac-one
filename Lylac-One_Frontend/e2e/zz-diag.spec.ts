import { test } from "@playwright/test";

// TEMPORARY diagnostic for CI (removed in the next commit): what holds each #contact on /sunrise.
test("DIAG sunrise contact sections", async ({ page }) => {
  await page.goto("/sunrise");
  await page.waitForLoadState("networkidle");
  const info = await page.evaluate(() => Array.from(document.querySelectorAll("#contact")).map((node) => {
    const path: string[] = [];
    let el: Element | null = node;
    while (el && path.length < 12) {
      path.push(`${el.tagName.toLowerCase()}${el.id ? "#" + el.id : ""}${el.getAttribute("data-section") ? "[" + el.getAttribute("data-section") + "]" : ""}.${(el.getAttribute("class") || "").split(" ").slice(0, 2).join(".")}`);
      el = el.parentElement;
    }
    return path.join(" < ");
  }));
  console.log("DIAG contact count", info.length);
  info.forEach((line) => console.log("DIAG", line));
  const ids = await page.evaluate(() => Array.from(document.querySelectorAll("main section[id], section[id]")).map((s) => s.id).join(","));
  console.log("DIAG section ids", ids);
});

test.describe("DIAG phone", () => {
  test.use({ viewport: { width: 360, height: 780 } });
  test("DIAG review pages on a phone", async ({ page }) => {
    const AxeBuilder = (await import("@axe-core/playwright")).default;
    await page.route(/\/api\/v1\/storefront\/features/, (route) =>
      route.fulfill({ status: 200, contentType: "application/json", body: JSON.stringify({ offers: false, reviews: true, articles: false, analytics: false }) }),
    );
    await page.goto("/?view=auth");
    await page.getByPlaceholder("you@email.com").fill("asha@example.test");
    await page.getByPlaceholder("Enter password").fill("Journey1pass");
    await page.getByRole("button", { name: "Sign In", exact: true }).click();
    await page.getByText("Welcome back!").waitFor();
    await page.goto("/?view=tracking&id=4000&store=CITYCARE");
    await page.getByRole("heading", { name: /How was City Care Pharmacy/ }).waitFor({ timeout: 10000 }).catch(() => console.log("DIAG no heading"));
    console.log("DIAG overflow", await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth));
    await page.emulateMedia({ reducedMotion: "reduce" });
    const order = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
    order.violations.forEach((v) => console.log("DIAG order", v.id, v.nodes.map((n) => n.html.slice(0, 160)).join(" | ")));
    await page.goto("/city-care/about");
    await page.waitForLoadState("networkidle");
    console.log("DIAG about overflow", await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth));
    const about = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
    about.violations.forEach((v) => console.log("DIAG about", v.id, v.nodes.map((n) => n.html.slice(0, 160)).join(" | ")));
  });
});
