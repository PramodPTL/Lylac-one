import { expect, test } from "@playwright/test";

// Smoke journey: the storefront's first page loads and shows the app shell.
// It needs no backend, so it proves the build serves and hydrates.
test("home page loads", async ({ page }) => {
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));

  const response = await page.goto("/");
  expect(response?.status()).toBeLessThan(400);
  await expect(page).toHaveTitle(/Lylac One/);
  await expect(page.locator("body")).toBeVisible();
  expect(errors).toEqual([]);
});

// Module 1.4: only the storefront itself may frame its pages, and the page still works under
// the Content Security Policy (a blocked Next.js script would leave it without hydration).
test("pages carry the security policy and run under it", async ({ page }) => {
  const violations: string[] = [];
  page.on("console", (message) => {
    if (/Content[- ]Security[- ]Policy/i.test(message.text())) violations.push(message.text());
  });

  const response = await page.goto("/");
  const headers = response?.headers() ?? {};
  expect(headers["content-security-policy"]).toContain("frame-ancestors 'self'");
  expect(headers["content-security-policy"]).toMatch(/script-src 'self' 'nonce-[^']+'/);
  expect(headers["x-frame-options"]).toBe("SAMEORIGIN");
  expect(headers["access-control-allow-origin"]).toBeUndefined();

  await page.waitForLoadState("networkidle");
  expect(violations).toEqual([]);
});
