import { describe, expect, it, vi } from "vitest";

const loader = vi.hoisted(() => ({
  loadStoreBySlug: vi.fn(async () => ({
    name: "City Care",
    code: "CITY",
    configuration: { seo: { canonicalUrl: "https://citycare.example.in/" } },
  })),
  loadStoreProduct: vi.fn(),
}));
vi.mock("next/headers", () => ({ cookies: async () => new Map() }));
vi.mock("./storeLoader", () => loader);
vi.mock("@/modules/store/components/StoreShell", () => ({ StoreShell: () => null }));
vi.mock("@/modules/store/components/StoreHome", () => ({ StoreHome: () => null }));

import { generateMetadata as layoutMetadata } from "./layout";
import { generateMetadata as homeMetadata } from "./page";

const params = { params: Promise.resolve({ storeSlug: "city-care" }) };

describe("the store's canonical address", () => {
  it("belongs to the home page only, so product and category pages do not inherit it", async () => {
    expect((await layoutMetadata(params)).alternates).toBeUndefined();
    expect((await homeMetadata(params)).alternates).toEqual({ canonical: "https://citycare.example.in/" });
  });
});
