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
