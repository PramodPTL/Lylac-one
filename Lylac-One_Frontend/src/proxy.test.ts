// @vitest-environment node
import { afterEach, describe, expect, it, vi } from "vitest";
import { NextRequest } from "next/server";

// Storefront plan R5: while articles are switched off, a store's article addresses get the site's
// real 404 page from the proxy (the page itself streams after the 200 is sent). Every page keeps
// its Content Security Policy either way.
async function load(articles: boolean | "down") {
  vi.resetModules();
  const fetchMock = vi.fn(async () => {
    if (articles === "down") throw new Error("connection refused");
    return new Response(JSON.stringify({ offers: false, reviews: false, articles, analytics: false }), { status: 200 });
  });
  vi.stubGlobal("fetch", fetchMock);
  const { proxy } = await import("./proxy");
  return { proxy, fetchMock };
}

const request = (path: string) => new NextRequest(new URL(path, "https://shop.example.in"));
const rewrite = (response: Response) => response.headers.get("x-middleware-rewrite");

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("proxy (storefront plan R5)", () => {
  it("sends a store's article pages to the 404 page while articles are off", async () => {
    const { proxy } = await load(false);
    for (const path of ["/city-care/articles", "/city-care/articles/storing-medicines"]) {
      const response = await proxy(request(path));
      expect(rewrite(response)).toBe("https://shop.example.in/_lylac/not-found");
      expect(response.headers.get("Content-Security-Policy")).toContain("nonce-");
    }
  });

  it("leaves them alone while articles are on, and reads the switch once for a while", async () => {
    const { proxy, fetchMock } = await load(true);
    expect(rewrite(await proxy(request("/city-care/articles")))).toBeNull();
    expect(rewrite(await proxy(request("/city-care/articles/storing-medicines")))).toBeNull();
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it("never asks about other pages, and lets the page decide when the backend cannot answer", async () => {
    const off = await load(false);
    expect(rewrite(await off.proxy(request("/city-care")))).toBeNull();
    expect(rewrite(await off.proxy(request("/city-care/offers")))).toBeNull();
    expect(off.fetchMock).not.toHaveBeenCalled();
    const down = await load("down");
    expect(rewrite(await down.proxy(request("/city-care/articles")))).toBeNull();
  });
});
