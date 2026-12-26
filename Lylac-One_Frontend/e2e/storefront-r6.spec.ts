import { expect, test, type Page, type Request } from "@playwright/test";

// Storefront plan R6: structured data, and counters behind the analytics switch. Off by default
// (ADR 0044): nothing is sent. With the switch on, the store pages send batches of counters that
// carry only an event and its target, never a name, address or account.

const PARA = "Paracetamol 500 mg tablets";

async function jsonLd(page: Page): Promise<Record<string, unknown>[]> {
  const texts = await page.locator('script[type="application/ld+json"]').allTextContents();
  return texts.map((text) => JSON.parse(text));
}

test("store, category and product pages describe themselves for search engines", async ({ page }) => {
  await page.goto("/city-care");
  expect((await jsonLd(page)).some((data) => data["@type"] === "Pharmacy" && data.name === "City Care Pharmacy")).toBe(true);

  await page.goto("/city-care/product/paracetamol-500");
  await expect(page.getByRole("heading", { level: 1, name: PARA })).toBeVisible();
  const product = (await jsonLd(page)).find((data) => data["@type"] === "Product");
  expect(product).toBeTruthy();
  // reviews are off here, so no rating is claimed
  expect(product?.aggregateRating).toBeUndefined();
});

test("with analytics switched off, browsing sends no counters", async ({ page }) => {
  const sent: Request[] = [];
  page.on("request", (request) => { if (/\/api\/v1\/store\/events/.test(request.url())) sent.push(request); });
  await page.goto("/city-care");
  await page.goto("/city-care/product/paracetamol-500");
  await expect(page.getByRole("heading", { level: 1, name: PARA })).toBeVisible();
  await page.waitForTimeout(5000);
  await page.goto("/city-care/about");
  expect(sent).toHaveLength(0);
});

test("with analytics on, product views and adds are counted with no personal field", async ({ page }) => {
  const bodies: { events: Record<string, unknown>[] }[] = [];
  await page.route(/\/api\/v1\/storefront\/features/, (route) =>
    route.fulfill({ status: 200, contentType: "application/json", body: JSON.stringify({ offers: false, reviews: false, articles: false, analytics: true }) }),
  );
  await page.route(/\/api\/v1\/store\/events/, async (route) => {
    bodies.push(JSON.parse(route.request().postData() || "{}"));
    expect(route.request().url()).toContain("store=CITYCARE");
    await route.fulfill({ status: 202, body: "" });
  });
  await page.goto("/city-care/product/paracetamol-500");
  await expect(page.getByRole("heading", { level: 1, name: PARA })).toBeVisible();
  await page.getByRole("button", { name: "Add to cart" }).click();
  await expect.poll(() => bodies.flatMap((body) => body.events).map((e) => e.event), { timeout: 10_000 })
    .toEqual(expect.arrayContaining(["PRODUCT_VIEW", "ADD_TO_CART"]));
  for (const body of bodies) {
    expect(Object.keys(body)).toEqual(["events"]);
    for (const event of body.events) {
      expect(Object.keys(event).every((key) => key === "event" || key === "target")).toBe(true);
    }
  }
});
