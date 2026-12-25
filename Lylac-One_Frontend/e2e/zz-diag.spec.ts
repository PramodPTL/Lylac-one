import { test } from "@playwright/test";

// TEMPORARY diagnostic for CI (removed in the next commit): does a second #contact ever appear?
test("DIAG duplicate contact", async ({ page }) => {
  const logs: string[] = [];
  page.on("console", (m) => { if (m.type() === "error" || m.type() === "warning") logs.push(m.text().slice(0, 300)); });
  page.on("pageerror", (e) => logs.push("PAGEERROR " + e.message.slice(0, 300)));
  for (let i = 0; i < 25; i++) {
    await page.goto(i % 2 ? "/sunrise" : "/sunrise?x=" + i);
    const info = await page.evaluate(() => {
      const all = Array.from(document.querySelectorAll("#contact"));
      return {
        count: all.length,
        where: all.map((n) => {
          const path: string[] = [];
          let el: Element | null = n;
          while (el && path.length < 6) { path.push(`${el.tagName}${el.id ? "#" + el.id : ""}${el.hasAttribute("hidden") ? "[hidden]" : ""}`); el = el.parentElement; }
          return path.join("<");
        }),
        streaming: Array.from(document.querySelectorAll("div[hidden][id^='S:']")).map((d) => `${d.id}:${d.childElementCount}`),
      };
    });
    if (info.count !== 1 || info.streaming.length) console.log("DIAG", i, JSON.stringify(info));
  }
  console.log("DIAG done; console:", JSON.stringify(logs.slice(0, 15)));
});
