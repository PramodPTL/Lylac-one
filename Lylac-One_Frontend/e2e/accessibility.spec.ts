import { expect, test } from "@playwright/test";

// Plan module 7.4: every button a visitor can reach has a name a screen reader can say, and
// visitors who ask for reduced motion get no smooth scrolling. A full scan with an
// accessibility checker needs a new test dependency, which waits for the owner's approval.

const pages = ["/", "/?view=categories", "/?view=search", "/?view=auth"];

for (const path of pages) {
  test(`every visible button on ${path} has a name`, async ({ page }) => {
    await page.goto(path);
    await page.waitForLoadState("networkidle");
    const buttons = page.getByRole("button");
    const count = await buttons.count();
    const unnamed: string[] = [];
    for (let i = 0; i < count; i += 1) {
      const button = buttons.nth(i);
      if (!(await button.isVisible())) continue;
      const name = await button.evaluate((element) => {
        const label = element.getAttribute("aria-label") || element.getAttribute("title") || "";
        return (label || element.textContent || "").trim();
      });
      if (!name) unnamed.push(await button.evaluate((element) => element.outerHTML.slice(0, 120)));
    }
    expect(unnamed).toEqual([]);
  });
}

test("the page honours a request for reduced motion", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/");
  const duration = await page.evaluate(() => {
    const probe = document.createElement("div");
    probe.style.transition = "opacity 1s";
    document.body.appendChild(probe);
    const value = getComputedStyle(probe).transitionDuration;
    probe.remove();
    return value;
  });
  expect(parseFloat(duration)).toBeLessThan(0.01);
});
