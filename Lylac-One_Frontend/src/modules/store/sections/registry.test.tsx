import { cleanup, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it } from "vitest";
import type { StoreWithConfiguration } from "../services/store.service";
import { buildStoreExperience } from "../lib/storeExperience";
import type { HomeContext } from "./context";
import type { PlacedSection } from "./layout";
import { sectionComponent } from "./registry";

const experience = buildStoreExperience({
  id: 4,
  code: "CITYCARE",
  slug: "city-care",
  name: "City Care",
  image: null,
  configuration: {},
} as unknown as StoreWithConfiguration);

const ctx = {
  ...experience,
  theme: experience.brand.theme,
  content: experience.store.content,
  products: [],
  categories: [
    { id: 40, code: "PAIN", name: "Pain relief", slug: "pain", children: [] },
    { id: 41, code: "VIT", name: "Vitamins", slug: "vitamins", children: [] },
  ],
  offers: [],
  featuredProducts: [],
  productsState: "ready",
  catalogueCovered: true,
  onScroll: () => {},
  paymentMethods: [],
  onMarketplace: () => {},
  onSearchAll: () => {},
  onNotify: () => {},
  signedIn: false,
} as unknown as HomeContext;

function draw(type: string, settings: Record<string, unknown>, record: Partial<PlacedSection["record"]> = {}) {
  const Component = sectionComponent(type);
  if (!Component) throw new Error(`no component for ${type}`);
  const section: PlacedSection = { key: type, type, settings, record: { sectionType: type, ...record } };
  return render(<>{Component({ ctx, section })}</>);
}

afterEach(cleanup);

// Storefront plan §7.2: sections the new editor saves (settings version 1) get the R1b types.
describe("the section registry", () => {
  it("draws an arranged FAQ as an accordion and skips empty answers", () => {
    draw("FAQ", { v: 1, items: [{ question: "Do you deliver?", answer: "Yes, within 5 km." }, { question: "Empty" }] });
    expect(screen.getByRole("button", { name: "Do you deliver?" }).getAttribute("aria-expanded")).toBe("false");
    expect(screen.queryByText("Empty")).toBeNull();
  });

  it("shows only the store information parts an arranged store chose", () => {
    const { container } = draw("STORE_INFO", { v: 1, show: ["about"] });
    expect(container.querySelector("#about")).not.toBeNull();
    expect(container.querySelector("#contact")).toBeNull();
  });

  it("keeps every store information part on today's page", () => {
    const { container } = draw("STORE_INFO", {});
    expect(container.querySelector("#about")).not.toBeNull();
    expect(container.querySelector("#contact")).not.toBeNull();
  });

  it("draws nothing for suggested search terms", () => {
    const { container } = draw("SEARCH_TERMS", { v: 1, terms: ["paracetamol"] });
    expect(container.innerHTML).toBe("");
  });

  it("shows an offer's title and text and no code", () => {
    draw("OFFER", { v: 1, code: "SAVE10" }, { title: "Monsoon care", subtitle: "Ask in store" });
    expect(screen.getByText("Monsoon care")).toBeTruthy();
    expect(screen.queryByText(/SAVE10/)).toBeNull();
  });

  it("gives arranged categories a link to every category", () => {
    draw("CATEGORIES", { v: 1, categoryIds: [41] });
    expect(screen.getByRole("link", { name: /View all/ }).getAttribute("href")).toBe("/city-care/categories");
    expect(screen.getByText("Vitamins")).toBeTruthy();
    expect(screen.queryByText("Pain relief")).toBeNull();
  });
});
