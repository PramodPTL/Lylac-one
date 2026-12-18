import { describe, expect, it } from "vitest";
import { buildStoreExperience, DEFAULT_STORE_THEME } from "./storeExperience";
import { pageFromParam } from "../components/storePaging";
import type { StoreWithConfiguration } from "../services/store.service";

// The details API can leave any part of the configuration out, so the fixtures are partial.
type Config = StoreWithConfiguration["configuration"];

const bareStore = {
  id: 4,
  code: "CITYCARE",
  slug: "city-care",
  name: "City Care",
  image: null,
  configuration: {},
} as unknown as StoreWithConfiguration;

describe("buildStoreExperience", () => {
  it("shows only what the store set: no sample pictures, offers, reviews or numbers", () => {
    const { brand, details, store } = buildStoreExperience(bareStore);
    expect(brand.banner).toBeNull();
    expect(brand.heroImage).toBeNull();
    expect(brand.whyChoose).toEqual([]);
    expect(brand.whatsapp).toBe("");
    expect(brand).not.toHaveProperty("testimonials");
    expect(details).not.toHaveProperty("reviews");
    expect(details).not.toHaveProperty("ordersCompleted");
    expect(details.verified).toBe(false);
    expect(store.content.offers).toEqual([]);
    expect(JSON.stringify(brand)).not.toMatch(/pexels|Apollo|Reddy/i);
  });

  it("uses the platform colours without a theme, and the store's own when it has one", () => {
    expect(buildStoreExperience(bareStore).brand.theme.primary).toBe(DEFAULT_STORE_THEME.primary);
    const themed = buildStoreExperience({
      ...bareStore,
      coverImageUrl: "https://cdn.example/cover.jpg",
      configuration: { theme: { primaryColor: "#112233" } } as Config,
    });
    expect(themed.brand.theme.primary).toBe("#112233");
    expect(themed.brand.banner).toBe("https://cdn.example/cover.jpg");
  });

  it("picks text colours that stay readable on the store's colours", () => {
    const platform = buildStoreExperience(bareStore).brand.theme;
    expect(platform.onPrimary).toBe("#FFFFFF");
    expect(platform.onHero).toBe("#FFFFFF");
    const pale = buildStoreExperience({
      ...bareStore,
      configuration: { theme: { primaryColor: "#FDE047" } } as Config,
    }).brand.theme;
    expect(pale.onPrimary).toBe("#111827");
    expect(pale.onHero).toBe("#111827");
  });
});

describe("payment options shown for a store", () => {
  it("shows only the offline payment the store takes, never cards or UPI", () => {
    const store = {
      ...bareStore,
      configuration: {
        payment: { codEnabled: true, onlinePaymentEnabled: true, upiEnabled: true },
      } as Config,
    };
    expect(buildStoreExperience(store).details.paymentOptions).toBe("Cash on delivery");
  });

  it("asks the customer to contact the store when it takes no cash on delivery", () => {
    const store = {
      ...bareStore,
      configuration: {
        payment: { codEnabled: false, onlinePaymentEnabled: true, upiEnabled: true },
      } as Config,
    };
    expect(buildStoreExperience(store).details.paymentOptions).toBe("Contact store");
  });
});

describe("pageFromParam", () => {
  it("reads a page from 1 and falls back to 1", () => {
    expect(pageFromParam("3")).toBe(3);
    expect(pageFromParam(["2", "5"])).toBe(2);
    expect(pageFromParam("0")).toBe(1);
    expect(pageFromParam("abc")).toBe(1);
    expect(pageFromParam(undefined)).toBe(1);
  });
});
