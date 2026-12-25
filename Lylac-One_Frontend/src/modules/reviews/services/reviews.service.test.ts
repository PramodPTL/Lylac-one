import { afterEach, describe, expect, it, vi } from "vitest";

const calls: { method: string; url: string; body?: unknown; params?: unknown }[] = [];
vi.mock("@/lib/api", () => {
  const record = (method: string) => async (url: string, a?: unknown, b?: unknown) => {
    const withBody = method === "post" || method === "put";
    calls.push({ method, url, body: withBody ? a : undefined, params: ((withBody ? b : a) as { params?: unknown } | undefined)?.params });
    return { data: method === "get" ? { summary: { average: 4.2, count: 5, stars: [0, 0, 1, 2, 2] }, reviews: [{ id: 1 }], recordsTotal: 5, totalPages: 1 } : { id: 9 } };
  };
  return { default: { get: record("get"), post: record("post"), put: record("put"), delete: record("delete") } };
});

import {
  deleteProductReview, editStoreReview, getStoreReviews, reportReview, writeProductReview, writeStoreReview,
} from "./reviews.service";

afterEach(() => { calls.length = 0; });

describe("reviews service (storefront plan §11)", () => {
  it("reads the pharmacy's reviews for its own store", async () => {
    const list = await getStoreReviews("CITYCARE", 0, 5);
    expect(calls[0]).toMatchObject({ method: "get", url: "/api/v1/store/reviews", params: { store: "CITYCARE", page: 0, count: 5 } });
    expect(list.summary.count).toBe(5);
    expect(list.reviews).toHaveLength(1);
  });

  it("writes, changes and reports through the customer's routes with the store", async () => {
    await writeStoreReview(5012, "CITYCARE", { rating: 5, body: "Kind" });
    await editStoreReview(5012, "CITYCARE", { rating: 4 });
    await writeProductReview(101, "CITYCARE", { rating: 4, description: "Fine", orderId: 5012 });
    await deleteProductReview(101, 9, "CITYCARE");
    await reportReview("store", 3, "CITYCARE", "Not true");
    expect(calls.map((c) => `${c.method} ${c.url}`)).toEqual([
      "post /api/v1/auth/orders/5012/review",
      "put /api/v1/auth/orders/5012/review",
      "post /api/v1/auth/products/101/reviews",
      "delete /api/v1/auth/products/101/reviews/9",
      "post /api/v1/auth/reviews/store/3/report",
    ]);
    expect(calls.every((c) => (c.params as { store?: string }).store === "CITYCARE")).toBe(true);
    expect(calls[2].body).toEqual({ rating: 4, description: "Fine", orderId: 5012 });
  });
});
