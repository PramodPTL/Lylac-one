import { offeredMethods, paymentLabel, type PaymentMethod } from "@/modules/order/lib/checkout";
import { describe, expect, it } from "vitest";
import { buildStoreExperience, DEFAULT_STORE_THEME , formatBusinessHours } from "./storeExperience";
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
  const names = (methods: PaymentMethod[]) => offeredMethods(methods).map((method) => paymentLabel(method).label);

  it("shows only the offline payments the store takes, never cards or UPI", () => {
    expect(
      names([
        { code: "cod", paymentType: "COD", defaultSelected: true },
        { code: "stripe", paymentType: "CREDITCARD", defaultSelected: false },
      ]),
    ).toEqual(["Cash on delivery"]);
  });

  it("names nothing when the store has no offline payment", () => {
    expect(names([])).toEqual([]);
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

describe("formatBusinessHours", () => {
  // Wednesday 23 December 2026 in India (still Tuesday evening in UTC)
  const wednesday = new Date("2026-12-22T20:00:00Z");
  const day = (dayOfWeek: number, more: Record<string, unknown> = {}) => ({
    dayOfWeek, openingTime: "09:00", closingTime: "21:30", closed: false, twentyFourHours: false, ...more,
  });

  it("shows today's hours, not the first day's", () => {
    const hours = [day(1), day(3, { openingTime: "10:00" })];
    expect(formatBusinessHours(hours, null, wednesday)).toBe("10 AM - 9:30 PM");
  });

  it("says when the store is closed today", () => {
    expect(formatBusinessHours([day(1), day(3, { closed: true })], null, wednesday)).toBe("Closed today");
  });

  it("claims nothing for a day that was not set", () => {
    expect(formatBusinessHours([day(1)], "fallback", wednesday)).toBe("fallback");
  });
});
