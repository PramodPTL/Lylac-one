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

test("Lylac-One's own pages, the help search and the forms follow the language; legal texts stay English", async ({ context, page, baseURL }) => {
  await context.addCookies([{ name: "lylac-lang", value: "hi", url: baseURL }]);
  await page.goto("/help");
  await expect(page.getByRole("heading", { level: 1, name: "हम कैसे मदद कर सकते हैं?" })).toBeVisible();
  await page.getByRole("searchbox").first().fill("पासवर्ड");
  await page.getByRole("link", { name: /मैं अपना पासवर्ड भूल गया/ }).first().click();
  await expect(page).toHaveURL(/\/help\/account\/forgot-password$/);
  await expect(page.getByText("ईमेल में आया लिंक खोलें और नया पासवर्ड रखें।")).toBeVisible();

  await page.goto("/for-pharmacies/demo");
  await page.getByRole("button", { name: "डेमो का अनुरोध करें" }).last().click();
  await expect(page.getByText("अपनी फ़ार्मेसी का नाम लिखें।")).toBeVisible();

  await page.goto("/legal/privacy");
  await expect(page.locator("article")).toHaveAttribute("lang", "en");
  await expect(page.getByText("यह पाठ केवल अंग्रेज़ी में है", { exact: false })).toBeVisible();
});

for (const code of ["hi", "gu", "kn", "pa"]) {
  test(`Lylac-One's own pages fit a small phone in ${code}`, async ({ context, page, baseURL }) => {
    await page.setViewportSize({ width: 360, height: 740 });
    await context.addCookies([{ name: "lylac-lang", value: code, url: baseURL }]);
    for (const path of ["/", "/for-pharmacies", "/for-pharmacies/demo", "/for-pharmacies/features", "/for-pharmacies/features/buy-and-stock", "/how-it-works", "/about", "/trust", "/contact", "/help", "/help/joining", "/medicines", "/pharmacies", "/updates"]) {
      await page.goto(path);
      await expect(page.locator("html"), path).toHaveAttribute("lang", code);
      await expect(page.getByRole("heading", { level: 1 }), path).toBeVisible();
      expect(await page.evaluate(() => document.documentElement.scrollWidth), path).toBeLessThanOrEqual(360);
    }
  });
}
