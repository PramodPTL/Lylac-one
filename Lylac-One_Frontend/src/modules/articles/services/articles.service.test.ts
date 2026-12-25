import { afterEach, describe, expect, it, vi } from "vitest";

const calls: { url: string; params?: unknown }[] = [];
let fail: { status: number } | null = null;
vi.mock("@/lib/api", () => ({
  default: {
    get: async (url: string, config?: { params?: unknown }) => {
      calls.push({ url, params: config?.params });
      if (fail) throw fail;
      return { data: url.endsWith("/articles")
        ? { articles: [{ id: 1, slug: "a" }], recordsTotal: 1, totalPages: 1 }
        : { id: 1, slug: "a", blocks: "not a list" } };
    },
  },
  isApiError: (error: unknown) => !!error && typeof (error as { status?: unknown }).status === "number",
}));

import { getArticle, listArticles } from "./articles.service";

afterEach(() => { calls.length = 0; fail = null; });

describe("articles service (storefront plan R5)", () => {
  it("asks for chosen articles by id, in order", async () => {
    const list = await listArticles({ ids: [4, 2], count: 3 });
    expect(calls[0]).toEqual({ url: "/api/v1/articles", params: { page: 0, count: 3, ids: "4,2" } });
    expect(list.articles).toHaveLength(1);
  });

  it("reads one article, and gives null for one that is not found", async () => {
    const article = await getArticle("a");
    expect(calls[0].url).toBe("/api/v1/articles/a");
    expect(article?.blocks).toEqual([]);
    expect(article?.related).toEqual([]);
    fail = { status: 404 };
    expect(await getArticle("draft")).toBeNull();
    fail = { status: 500 };
    await expect(getArticle("a")).rejects.toEqual({ status: 500 });
  });
});
