import type { ReactNode } from "react";
import type { NormalizedCategory, NormalizedProduct } from "@/modules/medicine/services/medicine.service";
import type { StoreBrand, StoreContent, StoreDetails, StoreInfo, StoreTheme } from "../lib/storeExperience";
import type { ProductHandlers } from "./common";

// An offer the store set up in its configuration (see buildStoreExperience).
export interface StoreOffer {
  title?: string;
  subtitle?: string;
  color?: string;
}

export type CategoryWithIcon = NormalizedCategory & { icon?: string | null };

/** Everything the home page sections read: the store, its data and the shopper's actions. */
export interface HomeContext extends ProductHandlers {
  store: StoreInfo;
  brand: StoreBrand;
  details: StoreDetails;
  theme: StoreTheme;
  content: StoreContent;
  products: NormalizedProduct[];
  categories: CategoryWithIcon[];
  offers: StoreOffer[];
  /** How many live offer codes the store has (storefront plan R3); 0 while offers are switched off. */
  liveOffers?: number;
  /** The products the pharmacy put in its featured group. */
  featuredProducts: NormalizedProduct[];
  productsState: "ready" | "loading" | "error";
  onRetryProducts?: () => void;
  /** True when the category rows already show every product of the home list. */
  catalogueCovered: boolean;
  /** The category rows drawn inside the catalogue section. */
  categoryRows?: ReactNode;
  onScroll: (id: string) => void;
  onOpenCategory?: (category: NormalizedCategory) => void;
  /** The names of the ways to pay that checkout offers; none while unknown. */
  paymentMethods: string[];
  onMarketplace: () => void;
  onSearchAll: () => void;
  onNotify: () => void;
  signedIn: boolean;
}
