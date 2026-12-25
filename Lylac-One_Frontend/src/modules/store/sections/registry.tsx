"use client";

// Section type -> component (storefront plan §7.2). A record saved by the new editor carries
// settings version 1 and gets the R1b behaviour; today's page (the default layout) keeps the R1a
// components so an existing store looks the same. A type the storefront does not know is skipped.
import type { ReactNode } from "react";
import { BuyAgainRow } from "../components/BuyAgainRow";
import { OffersSection } from "@/modules/offers/components/OffersSection";
import { ReviewsSection } from "@/modules/reviews/components/ReviewsSection";
import { ArticlesSection } from "@/modules/articles/components/ArticlesSection";
import {
  BannerSection,
  CatalogueSection,
  CategoriesSection,
  FeaturedProductsSection,
  HeroSection,
  LegacyOffersSection,
} from "./catalogSections";
import {
  BannerCarouselSection,
  BrandsSection,
  BuyAgainSection,
  CategoryGridSection,
  FaqSection,
  HealthConcernsSection,
  OfferCardSection,
  ProductRowSection,
  QuickActionsSection,
  RecentlyViewedSection,
} from "./arrangedSections";
import { FeaturesSection, STORE_INFO_PARTS, StoreInfoSection, type StoreInfoPart } from "./infoSections";
import type { HomeContext } from "./context";
import type { PlacedSection } from "./layout";
import { settingsVersion } from "./settings";

export type SectionComponent = (props: { ctx: HomeContext; section: PlacedSection }) => ReactNode;

const arranged = (section: PlacedSection) => settingsVersion(section.settings) >= 1;

function storeInfoParts(section: PlacedSection): StoreInfoPart[] | undefined {
  if (!arranged(section) || !Array.isArray(section.settings.show)) return undefined;
  return section.settings.show.filter((part): part is StoreInfoPart =>
    (STORE_INFO_PARTS as readonly unknown[]).includes(part));
}

const REGISTRY: Record<string, SectionComponent> = {
  HERO: ({ ctx }) => <HeroSection ctx={ctx} />,
  OFFER_LIST: ({ ctx }) => <LegacyOffersSection ctx={ctx} />,
  OFFER: ({ ctx, section }) => <OfferCardSection ctx={ctx} section={section} />,
  // the store's live offer codes (R3); draws nothing while offers are switched off
  OFFERS: ({ ctx, section }) => <OffersSection ctx={ctx} section={section} />,
  REVIEWS: ({ ctx, section }) => <ReviewsSection ctx={ctx} section={section} />,
  // published articles from Lylac-One's health library (R5); draws nothing while articles are off
  ARTICLES: ({ ctx, section }) => <ArticlesSection ctx={ctx} section={section} />,
  BANNER: ({ ctx, section }) => (section.record ? <BannerSection ctx={ctx} section={section.record} /> : null),
  BANNER_CAROUSEL: ({ ctx, section }) => <BannerCarouselSection ctx={ctx} section={section} />,
  QUICK_ACTIONS: ({ ctx, section }) => <QuickActionsSection ctx={ctx} section={section} />,
  CATEGORIES: ({ ctx, section }) =>
    arranged(section) ? <CategoryGridSection ctx={ctx} section={section} /> : <CategoriesSection ctx={ctx} />,
  HEALTH_CONCERNS: ({ ctx, section }) => <HealthConcernsSection ctx={ctx} section={section} />,
  PRODUCT_ROW: ({ ctx, section }) =>
    arranged(section) ? (
      <ProductRowSection ctx={ctx} section={section} first={section.firstRow} />
    ) : section.settings.source === "FEATURED" ? (
      <FeaturedProductsSection ctx={ctx} />
    ) : null,
  BRANDS: ({ ctx, section }) => <BrandsSection ctx={ctx} section={section} />,
  CATALOGUE: ({ ctx }) => <CatalogueSection ctx={ctx} />,
  BUY_AGAIN: ({ ctx, section }) =>
    arranged(section) ? <BuyAgainSection ctx={ctx} section={section} /> : <BuyAgainRow />,
  RECENTLY_VIEWED: ({ ctx, section }) => <RecentlyViewedSection ctx={ctx} section={section} />,
  FEATURES: ({ ctx }) => <FeaturesSection ctx={ctx} />,
  FAQ: ({ ctx, section }) => <FaqSection ctx={ctx} section={section} />,
  // feeds the search box (R2); nothing is drawn on the page
  SEARCH_TERMS: () => null,
  STORE_INFO: ({ ctx, section }) => <StoreInfoSection ctx={ctx} show={storeInfoParts(section)} />,
};

export function sectionComponent(type: string): SectionComponent | undefined {
  return REGISTRY[type];
}

export function knownSectionTypes(): string[] {
  return Object.keys(REGISTRY);
}
