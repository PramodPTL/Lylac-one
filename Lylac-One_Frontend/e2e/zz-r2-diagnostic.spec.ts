import { test, type Page } from "@playwright/test";

// TEMPORARY: prints what the R2 journeys that fail in CI see, because this environment cannot run
// a browser. Removed in the commit that fixes them.

async function dump(page: Page, label: string, fn: () => unknown) {
  const out = await page.evaluate(fn as () => unknown);
  console.log(`DIAG ${label}: ${JSON.stringify(out)}`);
}

async function describeAll(page: Page, label: string, selector: string) {
  const out = await page.evaluate((sel) => Array.from(document.querySelectorAll(sel)).map((el) => {
    const e = el as HTMLElement;
    const r = e.getBoundingClientRect();
    const path: string[] = [];
    for (let p: HTMLElement | null = e; p && path.length < 6; p = p.parentElement) {
      path.push(`${p.tagName.toLowerCase()}${p.id ? "#" + p.id : ""}${p.getAttribute("aria-label") ? `[${p.getAttribute("aria-label")}]` : ""}${p.getAttribute("role") ? `{${p.getAttribute("role")}}` : ""}`);
    }
    return { text: (e.innerText || "").slice(0, 60), aria: e.getAttribute("aria-label"), visible: r.width > 0 && r.height > 0, x: Math.round(r.x), w: Math.round(r.width), path: path.join(" < ") };
  }), selector);
  console.log(`DIAG ${label}: ${JSON.stringify(out)}`);
}

test("diag: search zinc ADD", async ({ page }) => {
  await page.goto("/city-care/search?q=zinc");
  await page.waitForLoadState("networkidle");
  await dump(page, "ADD buttons", () => Array.from(document.querySelectorAll("button")).filter((b) => b.innerText.trim() === "ADD").map((b) => {
    const path: string[] = [];
    for (let p: HTMLElement | null = b; p && path.length < 8; p = p.parentElement) path.push(`${p.tagName}${p.getAttribute("aria-label") ? `[${p.getAttribute("aria-label")}]` : ""}${p.getAttribute("role") ? `{${p.getAttribute("role")}}` : ""}`);
    return path.join(" < ") + " :: " + (b.closest("[class]")?.parentElement?.innerText || "").slice(0, 120);
  }));
});

test("diag: home paracetamol buttons", async ({ page }) => {
  await page.goto("/city-care");
  await page.waitForLoadState("networkidle");
  await dump(page, "para buttons", () => Array.from(document.querySelectorAll("button")).filter((b) => /Paracetamol 500 mg tablets/.test(b.getAttribute("aria-label") || b.innerText)).map((b) => {
    const r = b.getBoundingClientRect();
    return `${b.getAttribute("aria-label") || b.innerText.slice(0, 50)} | visible=${r.width > 0 && r.height > 0} | y=${Math.round(r.y)}`;
  }));
});

test("diag: categories pain relief links", async ({ page }) => {
  await page.goto("/city-care/categories");
  await page.waitForLoadState("networkidle");
  await describeAll(page, "pain links", "a[href*='/category/']");
});

test("diag: sunrise related", async ({ page }) => {
  const calls: string[] = [];
  page.on("response", (r) => { if (/related|bundled|product/.test(r.url())) calls.push(`${r.status()} ${r.url()}`); });
  await page.goto("/sunrise/product/sr-ors");
  await page.waitForLoadState("networkidle");
  console.log(`DIAG related calls: ${JSON.stringify(calls)}`);
  await dump(page, "headings", () => Array.from(document.querySelectorAll("h1,h2,h3")).map((h) => `${h.tagName}:${(h as HTMLElement).innerText.slice(0, 50)}`));
});

test.describe("phone", () => {
  test.use({ viewport: { width: 360, height: 780 } });

  test("diag: cart and checkout overflow", async ({ page }) => {
    await page.goto("/city-care/product/paracetamol-500");
    await page.getByRole("button", { name: "Add to cart" }).click();
    await page.waitForTimeout(1500);
    for (const path of ["/city-care/cart", "/city-care/checkout"]) {
      await page.goto(path);
      await page.waitForLoadState("networkidle");
      await dump(page, `${path} width`, () => ({ sw: document.documentElement.scrollWidth, iw: window.innerWidth,
        wide: Array.from(document.querySelectorAll("body *")).filter((el) => {
          const r = el.getBoundingClientRect();
          return r.right > window.innerWidth + 0.5 && getComputedStyle(el).position !== "fixed";
        }).slice(-8).map((el) => {
          const r = el.getBoundingClientRect();
          return `${el.tagName}.${String((el as HTMLElement).className).slice(0, 80)} right=${Math.round(r.right)} w=${Math.round(r.width)} text=${(el as HTMLElement).innerText?.slice(0, 40)}`;
        }) }));
    }
  });

  test("diag: menu sheet", async ({ page }) => {
    await page.goto("/city-care");
    await page.waitForLoadState("networkidle");
    await dump(page, "menu buttons", () => Array.from(document.querySelectorAll("button")).filter((b) => /menu/i.test(b.getAttribute("aria-label") || b.innerText)).map((b) => `${b.getAttribute("aria-label") || b.innerText} visible=${b.getBoundingClientRect().width > 0}`));
    await page.getByRole("button", { name: /menu/i }).first().click();
    await page.waitForTimeout(800);
    await describeAll(page, "after open", "a,[role=dialog],nav");
  });
});
