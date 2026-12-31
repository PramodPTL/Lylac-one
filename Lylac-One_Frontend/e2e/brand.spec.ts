import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

// Lylac-One's own pages (brand site plan). Each page added by a phase goes into BRAND_PAGES here.
const BRAND_PAGES: { path: string; heading: RegExp }[] = [
  { path: "/how-it-works", heading: /How Lylac-One works/ },
  { path: "/about", heading: /Your pharmacy knows you/ },
  { path: "/for-pharmacies", heading: /own online store, under your own name/ },
  { path: "/for-pharmacies/demo", heading: /Request a demo/ },
  { path: "/for-pharmacies/features", heading: /What your pharmacy can do/ },
  { path: "/for-pharmacies/features/sell-online", heading: /Sell online/ },
  { path: "/for-pharmacies/features/counter-billing", heading: /Bill at the counter/ },
  { path: "/for-pharmacies/features/buy-and-stock", heading: /Buy and stock/ },
  { path: "/for-pharmacies/features/money", heading: /Money/ },
  { path: "/for-pharmacies/features/gst-and-reports", heading: /GST billing and reports/ },
  { path: "/for-pharmacies/features/team", heading: /Team/ },
  { path: "/trust", heading: /Trust and safety/ },
  { path: "/contact", heading: /Contact/ },
  { path: "/medicines", heading: /Medicines/ },
  { path: "/pharmacies", heading: /Pharmacies on Lylac-One/ },
  { path: "/pharmacies/pune", heading: /Pharmacies in / },
  { path: "/updates", heading: /What's new/ },
  { path: "/help", heading: /How can we help/ },
  { path: "/help/ordering", heading: /Ordering/ },
  { path: "/help/ordering/cancel-an-order", heading: /How do I cancel an order/ },
  { path: "/legal/privacy", heading: /Privacy policy/ },
  { path: "/legal/terms", heading: /Terms of use/ },
  { path: "/legal/refunds", heading: /Cancellations and refunds/ },
  { path: "/legal/delivery", heading: /Delivery and pickup/ },
  { path: "/legal/prescriptions", heading: /Prescription medicines/ },
  { path: "/legal/cookies", heading: /Cookies and storage/ },
  { path: "/legal/grievance", heading: /Complaints and grievance officer/ },
];

const FEATURE_PAGES = BRAND_PAGES.map((entry) => entry.path).filter((path) => path.startsWith("/for-pharmacies/features/"));
const NOT_BUILT = /quotation|offline billing|batch recall|purchase orders|GST compliant|24\s?[x×]\s?7/i;

const noSidewaysScroll = (page: Page) =>
  page.evaluate(() => document.documentElement.scrollWidth <= document.documentElement.clientWidth);

for (const { path, heading } of BRAND_PAGES) {
  for (const theme of ["light", "dark"] as const) {
    test(`${path} fits a phone and a desktop and passes the accessibility scan in ${theme} mode`, async ({ page }) => {
      await page.emulateMedia({ reducedMotion: "reduce" });
      await page.addInitScript((value) => window.localStorage.setItem("lylac-theme", JSON.stringify(value)), theme);
      const response = await page.goto(path);
      expect(response?.status()).toBe(200);
      await expect(page.getByRole("heading", { level: 1 })).toHaveText(heading);
      await expect(page.locator("html")).toHaveClass(theme === "dark" ? /dark/ : /^(?!.*dark)/);
      for (const width of [360, 1280]) {
        await page.setViewportSize({ width, height: 800 });
        expect(await noSidewaysScroll(page), `${width}px`).toBe(true);
        const login = await page.getByRole("banner").getByRole("link", { name: "Login" }).boundingBox();
        expect((login?.x ?? 0) + (login?.width ?? width), `${width}px header margin`).toBeLessThanOrEqual(width - 12);
        const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
        expect(results.violations.map((v) => `${width}px ${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(" | ")}`)).toEqual([]);
      }
    });
  }

  test(`${path} has its own title, description and canonical address`, async ({ page }) => {
    await page.goto(path);
    await expect(page).toHaveTitle(/ \| Lylac-One$/);
    await expect(page.locator('meta[name="description"]')).toHaveAttribute("content", /.{40,}/);
    await expect(page.locator('link[rel="canonical"]')).toHaveAttribute("href", new RegExp(`${path}$`));
  });
}

test("the cart count survives moving between the home page and a brand page", async ({ page }) => {
  await page.goto("/city-care/product/paracetamol-500");
  await page.getByRole("button", { name: /add to cart/i }).first().click();
  await expect.poll(() => page.evaluate(() => window.localStorage.getItem("lylac-carts") ?? "")).toContain("CITYCARE");

  await page.goto("/");
  const inTopBar = page.getByRole("button", { name: "Cart, 1 item" });
  await expect(inTopBar.first()).toBeVisible();
  // A full page load would drop this mark: the pages must share one root layout.
  await page.evaluate(() => Object.assign(window, { sameDocument: true }));

  await page.getByRole("contentinfo").getByRole("link", { name: "How it works" }).click();
  await expect(page.getByRole("heading", { level: 1 })).toHaveText(/How Lylac-One works/);
  await expect(page.getByRole("link", { name: "Cart, 1 item" })).toBeVisible();

  await page.getByRole("link", { name: "Lylac-One home" }).click();
  await expect(inTopBar.first()).toBeVisible();
  expect(await page.evaluate(() => "sameDocument" in window)).toBe(true);
});

test("every link in the strip, menus and footer opens a page", async ({ page, request }) => {
  for (const path of ["/", "/how-it-works"]) {
    await page.goto(path);
    await expect(page.getByRole("contentinfo")).toBeVisible();
    // the menus' links are in the page while closed
    const hrefs = await page.locator('nav a[href^="/"], footer a[href^="/"]').evaluateAll((links) => [
      ...new Set(links.map((link) => link.getAttribute("href") ?? "")),
    ]);
    expect(hrefs.length).toBeGreaterThan(4);
    for (const href of hrefs) expect((await request.get(href)).status(), href).toBe(200);
  }
});

test("the home page keeps its shopping sections and adds Lylac-One's own below them", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "Need help?" })).toBeVisible();
  const headings = await page.getByRole("main").getByRole("heading", { level: 2 }).allTextContents();
  const at = (name: string) => headings.findIndex((heading) => heading.includes(name));
  expect(at("Find a pharmacy near you"), headings.join(" | ")).toBeGreaterThanOrEqual(0);
  expect(at("Featured Medicines")).toBeGreaterThan(at("Find a pharmacy near you"));
  const added = ["How it works", "Why your own pharmacy", "Do you own a pharmacy?", "Trust and safety", "Common questions", "Need help?"];
  expect(headings.slice(-added.length)).toEqual(added);
  expect(at("How it works")).toBeGreaterThan(at("Featured Medicines"));

  await page.getByText("How do I cancel an order?").click();
  await page.getByRole("main").getByRole("link", { name: "Request a demo" }).click();
  await expect(page).toHaveURL(/\/for-pharmacies\/demo$/);
});

for (const theme of ["light", "dark"] as const) {
  test(`the home page fits a phone and a desktop and passes the accessibility scan in ${theme} mode`, async ({ page }) => {
    await page.emulateMedia({ reducedMotion: "reduce" });
    await page.addInitScript((value) => window.localStorage.setItem("lylac-theme", JSON.stringify(value)), theme);
    await page.goto("/");
    await page.waitForLoadState("networkidle");
    for (const width of [360, 1280]) {
      await page.setViewportSize({ width, height: 800 });
      await page.getByRole("heading", { name: "Need help?" }).scrollIntoViewIfNeeded();
      expect(await noSidewaysScroll(page), `${width}px`).toBe(true);
      const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
      expect(results.violations.map((v) => `${width}px ${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(" | ")}`)).toEqual([]);
    }
  });
}

test("an area without a pharmacy invites its owner to join", async ({ page }) => {
  await page.route("**/api/v1/nearbyStore*", (route) =>
    route.fulfill({ json: { data: [], recordsTotal: 0, totalPages: 0 }, headers: { "access-control-allow-origin": "*" } }));
  await page.addInitScript(() =>
    window.localStorage.setItem("lylac-location", JSON.stringify({ label: "Leh", latitude: 34.15, longitude: 77.58 })));
  await page.goto("/");
  await expect(page.getByText("Own a pharmacy here?")).toBeVisible();
  await page.getByRole("link", { name: "Join us" }).click();
  await expect(page).toHaveURL(/\/for-pharmacies$/);
});

test("a menu opens from the strip and leads to its screen", async ({ page }) => {
  await page.goto("/");
  await page.getByRole("button", { name: "Pharmacies", exact: true }).click();
  await page.getByRole("link", { name: "Recently visited shops" }).click();
  await expect(page).toHaveURL(/view=recent-shops/);
});

test("on a phone, the brand pages have a drawer menu and the home page shows the footer", async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 740 });
  await page.goto("/how-it-works");
  await page.getByRole("button", { name: "Menu" }).click();
  await page.getByRole("dialog").getByRole("link", { name: "Categories" }).click();
  await expect(page).toHaveURL(/\/categories$/);

  await page.goto("/");
  const footer = page.getByRole("contentinfo");
  await footer.scrollIntoViewIfNeeded();
  await expect(footer.getByRole("link", { name: "Find a pharmacy" })).toBeVisible();
  expect(await noSidewaysScroll(page)).toBe(true);
});

test("old help and legal links open the new pages, and the profile menu leads to them", async ({ page, request }) => {
  for (const [id, path] of [["help", "/help"], ["about", "/about"], ["contact", "/contact"], ["terms", "/legal/terms"], ["privacy-policy", "/legal/privacy"]]) {
    const answer = await request.get(`/?view=profile-sub&id=${id}`, { maxRedirects: 0 });
    expect(answer.status(), id).toBe(308);
    expect(new URL(answer.headers().location, "http://localhost").pathname + new URL(answer.headers().location, "http://localhost").search).toBe(path);
  }
  await page.goto("/?view=profile");
  await page.getByRole("main").getByRole("button", { name: "Terms" }).click();
  await expect(page).toHaveURL(/\/legal\/terms$/);
});

test("sample company details are labelled, and legal texts say they are drafts", async ({ page }) => {
  await page.goto("/legal/grievance");
  const main = page.getByRole("main");
  await expect(main.getByText("Draft, to be reviewed by a lawyer")).toBeVisible();
  await expect(main.getByText("Sample", { exact: true })).toHaveCount(6);
  await expect(main.locator('a[href^="tel:"], a[href^="mailto:"]')).toHaveCount(0);
});

test("search engines get the brand pages and no sample detail", async ({ request }) => {
  expect(await (await request.get("/sitemap.xml")).text()).toContain("/brand-sitemap.xml</loc>");
  const map = await (await request.get("/brand-sitemap.xml")).text();
  for (const { path } of BRAND_PAGES) expect(map).toContain(`${path}</loc>`);
  expect(map).not.toMatch(/\/\/[^/]+\/(account|stories|for-pharmacies\/pricing)</);
  const about = await (await request.get("/about")).text();
  const data = /<script type="application\/ld\+json"[^>]*>(.*?)<\/script>/.exec(about)?.[1] ?? "";
  expect(data).toContain("Organization");
  expect(data).not.toMatch(/sample|00000|example\.com/i);
});

test("a pharmacy owner asks for a demo", async ({ page }) => {
  await page.goto("/for-pharmacies");
  await page.getByRole("link", { name: "Request a demo" }).first().click();
  await expect(page).toHaveURL(/\/for-pharmacies\/demo$/);
  const form = page.getByRole("form", { name: "Request a demo" });
  await form.getByRole("button", { name: "Request a demo" }).click();
  await expect(form.getByLabel("Your name")).toBeFocused();
  await expect(form.getByText("Enter a 10-digit phone number.")).toBeVisible();

  await form.getByLabel("Your name").fill("Asha Demo");
  await form.getByLabel("Pharmacy name").fill("Demo Medicals");
  await form.getByLabel("City or town").fill("Pune");
  await form.getByLabel("Phone number").fill("90000 00001");
  await form.getByLabel("Best time to call").selectOption("Evening");
  const [sent] = await Promise.all([
    page.waitForRequest((request) => request.method() === "POST" && request.url().includes("/api/v1/leads")),
    form.getByRole("button", { name: "Request a demo" }).click(),
  ]);
  expect(sent.postDataJSON()).toEqual({ name: "Asha Demo", pharmacyName: "Demo Medicals", city: "Pune", phone: "90000 00001", bestTime: "EVENING", website: "" });
  await expect(page.getByRole("status")).toContainText("We have your request");
});

test("the owner pages show no feature that is not built", async ({ page }) => {
  for (const path of ["/for-pharmacies", "/for-pharmacies/features", ...FEATURE_PAGES]) {
    await page.goto(path);
    await expect(page.getByRole("main").getByRole("heading", { level: 1 })).toBeVisible();
    await expect(page.getByRole("main").getByText(NOT_BUILT), path).toHaveCount(0);
  }
  await page.goto("/for-pharmacies");
  await expect(page.getByRole("main").getByText("Purchase bills")).toBeVisible();
});

test("an owner opens a feature group, and goes on to another one and to the demo form", async ({ page }) => {
  await page.goto("/for-pharmacies");
  await page.getByRole("main").getByRole("link", { name: /^More about: / }).first().click();
  await expect(page).toHaveURL(/\/for-pharmacies\/features\/sell-online$/);
  await expect(page.getByRole("main").getByRole("img")).toHaveCount(2);
  const more = page.getByRole("main").getByRole("listitem").getByRole("link");
  await expect(more).toHaveCount(FEATURE_PAGES.length - 1); // every group but this one
  await more.first().click();
  await expect(page).toHaveURL(/\/for-pharmacies\/features\/counter-billing$/);
  await page.getByRole("main").getByRole("link", { name: "Request a demo" }).click();
  await expect(page).toHaveURL(/\/for-pharmacies\/demo$/);
});

test("pricing is not found and not linked until it is published", async ({ page, request }) => {
  for (const path of ["/for-pharmacies/pricing", "/for-pharmacies/features/nothing"]) expect((await request.get(path)).status(), path).toBe(404);
  for (const path of ["/", "/for-pharmacies", "/for-pharmacies/features"]) {
    await page.goto(path);
    await expect(page.getByRole("contentinfo")).toBeVisible();
    await expect(page.locator('a[href*="pricing"]'), path).toHaveCount(0);
  }
});

test("a visitor finds a help article, and /support opens the help centre", async ({ page, request }) => {
  const old = await request.get("/support", { maxRedirects: 0 });
  expect(old.status()).toBe(308);
  expect(old.headers().location).toMatch(/\/help$/);
  await page.goto("/help");
  await page.getByRole("searchbox", { name: /Search/ }).fill("refund");
  await page.getByRole("main").getByRole("link", { name: "How do I get my money back?" }).first().click();
  await expect(page).toHaveURL(/\/help\/returns\/get-money-back$/);
  await page.getByRole("button", { name: "No", exact: true }).click();
  await expect(page.getByRole("main").getByRole("link", { name: /contact|question/i }).first()).toHaveAttribute("href", /^\/contact/);
  for (const path of ["/help/nothing", "/help/ordering/nothing"]) expect((await request.get(path)).status(), path).toBe(404);
});

test("a customer reports a problem with an order and checks the ticket", async ({ page }) => {
  await page.goto("/contact?topic=RETURN&order=4001&pharmacy=City+Care#ticket");
  const form = page.getByRole("form", { name: "Send us your question" });
  await expect(form.getByLabel("Order number (optional)")).toHaveValue("4001");
  await form.getByLabel("Your name").fill("Asha Demo");
  await form.getByLabel("Phone number").fill("90000 00001");
  await form.getByLabel("What happened?").fill("One strip was missing from the packet.");
  const [sent] = await Promise.all([
    page.waitForRequest((request) => request.method() === "POST" && new URL(request.url()).pathname.endsWith("/api/v1/support/tickets")),
    form.getByRole("button", { name: "Send" }).click(),
  ]);
  expect(sent.postDataJSON()).toMatchObject({ audience: "CUSTOMER", topic: "RETURN", orderNumber: "4001", pharmacyName: "City Care", website: "" });
  await expect(page.getByRole("status").filter({ hasText: "LY-7KQ4M2XB" })).toBeVisible();

  const status = page.getByRole("form", { name: "Check a ticket" });
  await status.getByLabel("Ticket number").fill("LY-7KQ4M2XB");
  await status.getByLabel("Your phone number").fill("90000 00002");
  await status.getByRole("button").click();
  await expect(page.getByText(/No ticket has this number and phone number/)).toBeVisible();
  await status.getByLabel("Your phone number").fill("90000 00001");
  await status.getByRole("button").click();
  await expect(page.getByText("Please send us the batch number.")).toBeVisible();
  // the phone number never goes into an address
  expect(page.url()).not.toContain("90000");
});

test("a shopper finds a product across pharmacies and opens it at its pharmacy", async ({ page }) => {
  await page.goto("/medicines");
  await expect(page.getByRole("status")).toHaveText("1 product");
  await expect(page.getByText("Vitamin C 1000 mg tablets")).toHaveCount(0); // on a drug schedule
  await page.getByLabel("Search medicines").fill("zzz");
  await page.getByRole("search").getByRole("button", { name: "Search" }).click();
  await expect(page.getByText('No product matches "zzz".')).toBeVisible();
  await expect(page.locator('meta[name="robots"]')).toHaveAttribute("content", /noindex/);
  await page.getByRole("link", { name: "Show all" }).click();
  const card = page.getByRole("listitem").filter({ hasText: "Paracetamol 500 mg tablets" });
  await expect(card).toContainText("₹30");
  await expect(card).toContainText("In stock");
  await expect(card).toContainText("City Care Pharmacy");
  await card.getByRole("link").click();
  await expect(page).toHaveURL(/\/city-care\/product\/paracetamol-500$/);
});

test("a shopper finds a listed pharmacy by city and opens its store", async ({ page, request }) => {
  await page.goto("/");
  await page.getByRole("button", { name: "Pharmacies", exact: true }).first().click();
  await page.getByRole("link", { name: "Pharmacies by city" }).first().click();
  await expect(page).toHaveURL(/\/pharmacies$/);
  await expect(page.getByRole("status")).toHaveText("1 pharmacy");
  await expect(page.getByRole("main").getByText("Sunrise Medicals")).toHaveCount(0); // did not agree to be listed
  await page.getByRole("navigation", { name: "Cities" }).getByRole("link").first().click();
  await expect(page).toHaveURL(/\/pharmacies\/pune$/);
  await page.getByLabel("Pharmacy name").fill("zzz");
  await page.getByRole("search").getByRole("button", { name: "Search" }).click();
  await expect(page.getByText('No pharmacy here is called "zzz".')).toBeVisible();
  await expect(page.locator('meta[name="robots"]')).toHaveAttribute("content", /noindex/);
  await page.getByRole("link", { name: "Show all" }).click();
  await page.getByRole("link", { name: /^Open store ?: City Care Pharmacy$/ }).click();
  await expect(page).toHaveURL(/\/city-care$/);
  expect((await request.get("/pharmacies/nowhere")).status()).toBe(404);
});

test("stories are not found and not linked while there is none", async ({ page, request }) => {
  for (const path of ["/stories", "/stories/city-care"]) expect((await request.get(path)).status(), path).toBe(404);
  await page.goto("/for-pharmacies");
  await expect(page.getByRole("contentinfo")).toBeVisible();
  await expect(page.locator('a[href^="/stories"]')).toHaveCount(0);
});

test("old account and category links open the new addresses, with their filters", async ({ page, request }) => {
  for (const [old, now] of [
    ["/?view=categories", "/categories"],
    ["/?view=profile", "/account"],
    ["/?view=orders&status=active", "/account/orders?status=active"],
    ["/?view=tracking&id=4001&store=CITYCARE", "/account/orders/4001?store=CITYCARE"],
    ["/?view=profile-sub&id=addresses", "/account/addresses"],
  ]) {
    const answer = await request.get(old, { maxRedirects: 0 });
    expect(answer.status(), old).toBe(308);
    expect(answer.headers().location, old).toMatch(new RegExp(`${now.replace("?", "\\?")}$`));
  }
  expect((await request.get("/?view=search&q=vitamin", { maxRedirects: 0 })).status()).toBe(200);
  for (const path of ["/account/wallet", "/account/orders/abc", "/categories/abc"]) expect((await request.get(path)).status(), path).toBe(404);
  expect(await (await request.get("/robots.txt")).text()).toContain("Disallow: /account");

  await page.goto("/account");
  await expect(page.getByRole("heading", { level: 1, name: "Profile" })).toBeVisible();
  await expect(page.locator('meta[name="robots"]')).toHaveAttribute("content", /noindex/);
  await page.getByRole("button", { name: /Wishlist Saved medicines/ }).click();
  await expect(page).toHaveURL(/\/account\/wishlist$/);
  await page.goBack();
  await expect(page.getByRole("heading", { level: 1, name: "Profile" })).toBeVisible();
});

test("a saved pharmacy moves to the account at sign-in and can be removed there", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/city-care/about");
  await page.getByRole("main").getByRole("button", { name: /Save pharmacy/ }).click();
  await page.goto("/account/pharmacies");
  await expect(page.getByText(/saved on this device only/)).toBeVisible();
  await expect(page.getByRole("link", { name: "City Care Pharmacy" })).toHaveAttribute("href", "/city-care");

  await page.goto(`/?view=auth&next=${encodeURIComponent("/account/pharmacies")}`);
  await page.getByPlaceholder("you@email.com").fill("asha@example.test");
  await page.getByPlaceholder("Enter password").fill("Journey1pass");
  await page.getByRole("button", { name: "Sign In", exact: true }).click();
  await expect(page).toHaveURL(/\/account\/pharmacies$/);
  await expect(page.getByText(/saved on this device only/)).toHaveCount(0);
  await expect(page.getByRole("link", { name: "City Care Pharmacy" })).toBeVisible();
  await expect(page.locator("[data-sonner-toast]")).toHaveCount(0, { timeout: 10_000 });
  const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"]).analyze();
  expect(results.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(" | ")}`)).toEqual([]);

  await page.getByRole("button", { name: "Remove City Care Pharmacy" }).click();
  await expect(page.getByText("No saved pharmacies yet")).toBeVisible();
  await page.reload();
  await expect(page.getByText("No saved pharmacies yet")).toBeVisible();
});

test("an unknown legal page is not found", async ({ request }) => {
  expect((await request.get("/legal/nothing")).status()).toBe(404);
});

test("the shared parts are translated", async ({ page, context, baseURL }) => {
  await context.addCookies([{ name: "lylac-lang", value: "hi", url: baseURL }]);
  await page.goto("/how-it-works");
  await expect(page.getByRole("contentinfo").getByRole("link", { name: "यह कैसे काम करता है" })).toBeVisible();
});
