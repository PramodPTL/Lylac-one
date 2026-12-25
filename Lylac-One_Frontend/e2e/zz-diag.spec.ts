import { test } from "@playwright/test";

// TEMPORARY diagnostic for CI (removed in the next commit).
test("DIAG store article status", async ({ request, page }) => {
  for (const path of ["/city-care/articles", "/city-care/articles/storing-medicines", "/health", "/no-such-pharmacy"]) {
    const r = await request.get(path);
    const body = await r.text();
    console.log("DIAG", path, r.status(), JSON.stringify(r.headers()["content-type"]), body.length,
      /This page could not be found|not found|404/i.test(body), body.slice(0, 200).replace(/\s+/g, " "));
  }
  const features = await request.get("http://localhost:8080/api/v1/storefront/features");
  console.log("DIAG features", features.status(), await features.text());
  await page.goto("/sunrise");
  await page.waitForLoadState("networkidle");
  const info = await page.evaluate(() => Array.from(document.querySelectorAll("#contact")).map((node) => {
    const path: string[] = [];
    let el: Element | null = node;
    while (el && path.length < 16) {
      path.push(`${el.tagName.toLowerCase()}${el.id ? "#" + el.id : ""}[${(el.getAttribute("class") || "").split(" ").slice(0, 3).join(".")}]${el.getAttribute("data-section-target") ? "{" + el.getAttribute("data-section-target") + "}" : ""}`);
      el = el.parentElement;
    }
    return path.join(" < ");
  }));
  console.log("DIAG contact count", info.length);
  info.forEach((line) => console.log("DIAG", line));
  console.log("DIAG body children", await page.evaluate(() => Array.from(document.body.children).map((c) => `${c.tagName}.${c.className}`.slice(0, 80)).join(" | ")));
});
