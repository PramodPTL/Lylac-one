import { expect, test } from "@playwright/test";

// Storefront plan R1a: the home page is drawn by the section renderer. A store that has not
// arranged its page keeps today's page, in today's order, at phone, tablet and desktop widths.

const WIDTHS = [360, 768, 1280];

for (const width of WIDTHS) {
  test(`a store with no arranged sections keeps today's order at ${width} px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 900 });
    await page.goto("/city-care");
    // TEMPORARY diagnosis of a second #home at 768 px; removed in the next commit.
    await page.waitForLoadState("networkidle");
    const info = await page.evaluate(() =>
      Array.from(document.querySelectorAll("#home")).map((element) => {
        const chain: string[] = [];
        let node: Element | null = element;
        while (node && node !== document.body) {
          const cls = (node.getAttribute("class") || "").split(" ").slice(0, 4).join(".");
          chain.push(`${node.tagName}${node.id ? "#" + node.id : ""}${cls ? "." + cls : ""}${(node as HTMLElement).hidden ? "[hidden]" : ""}`);
          node = node.parentElement;
        }
        const box = (element as HTMLElement).getBoundingClientRect();
        return { top: box.top, height: box.height, chain: chain.reverse().join(" > ") };
      }),
    );
    console.log(`DEBUG-HOME ${width} ${JSON.stringify(info)}`);
    await expect(page.locator("#home")).toBeVisible();
    // The anchors the menu links to, in the order today's page draws them.
    const order = await page.evaluate(() =>
      ["home", "categories", "medicines", "about", "contact"].map((id) => {
        const element = document.getElementById(id);
        return element ? element.getBoundingClientRect().top + window.scrollY : null;
      }),
    );
    expect(order.every((top) => top !== null)).toBe(true);
    const tops = order as number[];
    expect([...tops].sort((a, b) => a - b)).toEqual(tops);
    // no sideways page scroll
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
    expect(overflow).toBeLessThanOrEqual(0);
  });
}
