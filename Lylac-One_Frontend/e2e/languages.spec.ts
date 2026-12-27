import { expect, test } from "@playwright/test";

// A shopper reads the storefront in an Indian language (src/i18n). Product names stay as the pharmacy wrote them.
test("a shopper changes the language, and it stays after a reload and on other pages", async ({ page }) => {
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));

  await page.goto("/city-care/product/paracetamol-500");
  await expect(page.locator("html")).toHaveAttribute("lang", "en");
  await expect(page.getByRole("button", { name: "Add to cart" })).toBeVisible();

  await page.getByRole("combobox", { name: "Language" }).filter({ visible: true }).selectOption("hi");
  await expect(page.locator("html")).toHaveAttribute("lang", "hi");
  await page.getByRole("button", { name: "कार्ट में जोड़ें" }).first().click();
  await expect(page.getByRole("heading", { level: 1, name: "Paracetamol 500 mg tablets" })).toBeVisible();

  await page.reload();
  await expect(page.locator("html")).toHaveAttribute("lang", "hi");
  await expect(page.getByRole("button", { name: "Add to cart" })).toHaveCount(0);

  await page.goto("/cart");
  await expect(page.getByRole("heading", { level: 1, name: "आपका कार्ट" })).toBeVisible();
  await expect(page.getByText("Paracetamol 500 mg tablets").first()).toBeVisible();
  expect(errors).toEqual([]);
});

for (const [code, cart] of [["gu", "તમારું કાર્ટ"], ["kn", "ನಿಮ್ಮ ಕಾರ್ಟ್"], ["pa", "ਤੁਹਾਡਾ ਕਾਰਟ"]]) {
  test(`the server sends the page in the chosen language: ${code}`, async ({ context, page, baseURL }) => {
    await context.addCookies([{ name: "lylac-lang", value: code, url: baseURL }]);
    await page.goto("/cart");
    await expect(page.locator("html")).toHaveAttribute("lang", code);
    await expect(page.getByRole("heading", { level: 1, name: cart })).toBeVisible();
  });
}
