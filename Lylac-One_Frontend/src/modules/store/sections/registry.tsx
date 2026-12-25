"use client";

// Section type -> component (storefront plan §7.2). R1a registers today's sections; later
// releases add types here. A type the storefront does not know is skipped.
import type { ReactNode } from "react";
import { BuyAgainRow } from "../components/BuyAgainRow";
import {
  BannerSection,
  CatalogueSection,
  CategoriesSection,
  FeaturedProductsSection,
  HeroSection,
  LegacyOffersSection,
} from "./catalogSections";
import { FeaturesSection, StoreInfoSection } from "./infoSections";
import type { HomeContext } from "./context";
import type { PlacedSection } from "./layout";

export type SectionComponent = (props: { ctx: HomeContext; section: PlacedSection }) => ReactNode;

const REGISTRY: Record<string, SectionComponent> = {
  HERO: ({ ctx }) => <HeroSection ctx={ctx} />,
  OFFER_LIST: ({ ctx }) => <LegacyOffersSection ctx={ctx} />,
  BANNER: ({ ctx, section }) => (section.record ? <BannerSection ctx={ctx} section={section.record} /> : null),
  CATEGORIES: ({ ctx }) => <CategoriesSection ctx={ctx} />,
  PRODUCT_ROW: ({ ctx, section }) =>
    section.settings.source === "FEATURED" ? <FeaturedProductsSection ctx={ctx} /> : null,
  CATALOGUE: ({ ctx }) => <CatalogueSection ctx={ctx} />,
  BUY_AGAIN: () => <BuyAgainRow />,
  FEATURES: ({ ctx }) => <FeaturesSection ctx={ctx} />,
  STORE_INFO: ({ ctx }) => <StoreInfoSection ctx={ctx} />,
};

export function sectionComponent(type: string): SectionComponent | undefined {
  return REGISTRY[type];
}

export function knownSectionTypes(): string[] {
  return Object.keys(REGISTRY);
}
