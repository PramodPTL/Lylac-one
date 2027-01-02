// Turns a store (with its configuration from the details endpoint) into what the
// store pages draw: brand, theme, details and content. Moved out of
// StoreStorefront so every page under /[storeSlug] shares it (plan module 4.2).

import { readableTextOn } from "@/lib/color";
import type { NormalizedStore, StoreWithConfiguration } from "@/modules/store/services/store.service";
import { english, type Translate } from "@/i18n/translate";

// The platform's own colours, used where a store has not set a theme.
export const DEFAULT_STORE_THEME = {
  primary: "#0F766E",
  secondary: "#0EA5E9",
  accent: "#ECFEFF",
  dark: "#134E4A",
  hero: "linear-gradient(135deg, #0F766E 0%, #0EA5E9 100%)",
  font: "Inter, sans-serif",
};

function parseConfiguration(value: unknown) {
  if (typeof value !== "string") return value || {};
  try {
    return JSON.parse(value);
  } catch {
    return {};
  }
}

// Settings a homepage section keeps in its configuration JSON (written by the admin app).
export interface SectionSettings {
  /** A typed link chosen in the new home page editor (storefront plan §7.4). */
  link?: unknown;
  showCTA?: boolean;
  showPrescriptionCTA?: boolean;
  ctaText?: string;
  features?: unknown;
}

export function parseSectionSettings(value: unknown): SectionSettings {
  const parsed: unknown = parseConfiguration(value);
  return parsed && typeof parsed === "object" ? (parsed as SectionSettings) : {};
}

// A record from the store's configuration JSON (sections, pages, policies, delivery zones...).
// The admin app writes these freely, so only the fields read here are named.
// A "why choose us" point on the store page.
export interface StoreFeature {
  title: string;
  desc?: string;
  icon?: string;
}

export interface ConfigRecord {
  id?: string | number;
  active?: boolean;
  published?: boolean;
  displayOrder?: number;
  sectionType?: string;
  title?: string;
  subtitle?: string;
  content?: string;
  imageUrl?: string;
  label?: string;
  url?: string;
  slug?: string;
  description?: string;
  pageId?: string | number;
  pageType?: string;
  policyType?: string;
  platform?: string;
  zoneName?: string;
  postalCode?: string;
  deliveryCharge?: number | null;
  configuration?: unknown;
  [field: string]: unknown;
}

function recordsFromConfiguration(value: unknown): ConfigRecord[] {
  if (Array.isArray(value)) return value;
  if (!value) return [];
  if (typeof value === "string")
    return recordsFromConfiguration(parseConfiguration(value));
  const wrapped = value as { data?: unknown; items?: unknown };
  if (Array.isArray(wrapped.data)) return wrapped.data;
  if (Array.isArray(wrapped.items)) return wrapped.items;
  return [];
}

/** The pharmacies are in India, so "today" is the day there, on the server and in the browser. */
function weekdayInIndia(now: Date): number {
  const name = new Intl.DateTimeFormat("en-US", { weekday: "short", timeZone: "Asia/Kolkata" }).format(now);
  return ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"].indexOf(name) + 1;
}

function formatTime(value: string | null) {
  if (!value) return "";
  const [hour, minute] = value.split(":").map(Number);
  if (!Number.isFinite(hour)) return value;
  const suffix = hour >= 12 ? "PM" : "AM";
  const displayHour = hour % 12 || 12;
  return `${displayHour}${minute ? `:${String(minute).padStart(2, "0")}` : ""} ${suffix}`;
}

/**
 * Today's opening hours (days are 1 = Monday to 7 = Sunday). Hours saved without days are read as
 * the same every day. A week with no entry for today says nothing about today.
 */
export function formatBusinessHours(
  hours: StoreWithConfiguration["configuration"]["hours"],
  fallback: string | null,
  now: Date = new Date(),
  t: Translate = english,
): string | null {
  const entries = Array.isArray(hours) ? hours : [];
  if (!entries.length) return fallback;
  const dated = entries.some((entry) => entry.dayOfWeek != null);
  const today = dated
    ? entries.find((entry) => entry.dayOfWeek === weekdayInIndia(now))
    : entries.find((entry) => !entry.closed) ?? entries[0];
  if (!today) return fallback;
  if (today.closed) return t("Closed today");
  if (today.twentyFourHours) return t("Open 24 hours");
  const openingTime = formatTime(today.openingTime);
  const closingTime = formatTime(today.closingTime);
  return openingTime && closingTime ? `${openingTime} - ${closingTime}` : fallback;
}

export function buildStoreExperience(store: StoreWithConfiguration, t: Translate = english) {
  const configuration = store.configuration || {};
  const merchant = configuration.merchant || store.raw || {};
  // Only what the store itself has set: no sample pharmacy, photos or numbers
  // stand in for missing data (plan module 4.6).
  const fallbackBrand = {
    slogan: store.shortDescription || t("Welcome to {name}", { name: store.name }),
    tagline:
      store.description || t("Shop healthcare essentials from {name}.", { name: store.name }),
    yearsInBusiness: 0,
    established: merchant.inBusinessSince
      ? new Date(merchant.inBusinessSince).getFullYear()
      : null,
    licenseNo: store.pharmacyLicenseNumber || "",
    ownerName: store.name,
    ownerTitle: t("Pharmacy Team"),
    ownerImage: store.image || null,
    contact: store.phone || "",
    whatsapp: store.whatsappNumber || "",
    banner: null as string | null,
    heroImage: null as string | null,
    whyChoose: [] as StoreFeature[],
    theme: DEFAULT_STORE_THEME,
  };
  const fallbackDetails = {
    description:
      store.description || t("Learn more about {name} and its services.", { name: store.name }),
    avgDelivery: t("at checkout"),
    deliveryRadius: t("Not specified"),
    minimumOrderAmount: null as number | null,
    license: store.pharmacyLicenseNumber || "",
  };
  const gatewayTheme = configuration.theme || {};
  const delivery = configuration.delivery || {};
  const payment = configuration.payment || {};
  const homepageSections = recordsFromConfiguration(
    configuration.homepageSections,
  )
    .filter((section) => section.active !== false)
    .sort((left, right) => (left.displayOrder || 0) - (right.displayOrder || 0));
  const heroSection = homepageSections.find(
    (section) => section.sectionType?.toUpperCase() === "HERO",
  );
  const primary =
    gatewayTheme.primaryColor ||
    fallbackBrand.theme.primary;
  const secondary =
    gatewayTheme.secondaryColor ||
    fallbackBrand.theme.secondary;
  const accent =
    gatewayTheme.accentColor ||
    fallbackBrand.theme.accent;
  const background =
    gatewayTheme.backgroundColor ||
    "#FFFFFF";
  const textColor =
    gatewayTheme.textColor ||
    fallbackBrand.theme.dark;
  const font =
    gatewayTheme.fontFamily ||
    fallbackBrand.theme.font;
  const logoUrl = store.logoUrl;
  const hours = formatBusinessHours(
    configuration.hours || [],
    store.hours ?? null,
    undefined,
    t,
  );
  const yearsInBusiness = merchant.inBusinessSince
    ? Math.max(
        0,
        new Date().getFullYear() -
          new Date(merchant.inBusinessSince).getFullYear(),
      )
    : fallbackBrand.yearsInBusiness;
  const brand = {
    ...fallbackBrand,
    slogan:
      heroSection?.title ||
      store.shortDescription ||
      fallbackBrand.slogan,
    tagline:
      heroSection?.subtitle ||
      store.description ||
      fallbackBrand.tagline,
    yearsInBusiness,
    established: merchant.inBusinessSince
      ? new Date(merchant.inBusinessSince).getFullYear()
      : fallbackBrand.established,
    licenseNo: store.pharmacyLicenseNumber || fallbackBrand.licenseNo,
    contact: store.phone || fallbackBrand.contact,
    whatsapp: store.whatsappNumber || fallbackBrand.whatsapp,
    banner: store.coverImageUrl || store.image || fallbackBrand.banner,
    heroImage:
      heroSection?.imageUrl ||
      store.coverImageUrl ||
      store.image ||
      fallbackBrand.heroImage,
    theme: {
      ...fallbackBrand.theme,
      primary,
      secondary,
      accent,
      background,
      dark: textColor,
      // Text on the page, and boxes that carry it: StoreShell swaps these two in dark mode.
      text: textColor,
      panel: accent,
      font,
      borderRadius:
        gatewayTheme.borderRadius || "12px",
      buttonStyle: gatewayTheme.buttonStyle,
      cardStyle: gatewayTheme.cardStyle,
      headerStyle: gatewayTheme.headerStyle,
      footerStyle: gatewayTheme.footerStyle,
      hero: `linear-gradient(135deg, ${primary} 0%, ${secondary} 100%)`,
      // The store's own main colour, kept in every theme for the white button on the hero band.
      brandPrimary: primary,
      // Text colours that stay readable on the store's own colours (plan module 7.4). The hero
      // starts at the primary colour behind large text, so it needs the large-text ratio there.
      onPrimary: readableTextOn(primary),
      onSecondary: readableTextOn(secondary),
      onDark: readableTextOn(textColor),
      onHero: readableTextOn(primary, 3),
    },
  };
  const deliveryTime =
    delivery.estimatedDeliveryMin != null &&
    delivery.estimatedDeliveryMax != null
      ? t("{minutes} min", { minutes: `${delivery.estimatedDeliveryMin}-${delivery.estimatedDeliveryMax}` })
      : delivery.estimatedDeliveryMin != null
        ? t("{minutes} min", { minutes: delivery.estimatedDeliveryMin })
        : fallbackDetails.avgDelivery;
  const deliveryZones = recordsFromConfiguration(
    configuration.deliveryZonesRecords,
  ).filter((zone) => zone.active !== false);
  const details = {
    ...fallbackDetails,
    description:
      store.description ||
      fallbackDetails.description,
    avgDelivery: deliveryTime,
    deliveryRadius:
      delivery.deliveryRadiusKm != null
        ? t("{distance} km", { distance: delivery.deliveryRadiusKm })
        : deliveryZones.length
          ? t("{count} delivery zones", { count: deliveryZones.length })
          : fallbackDetails.deliveryRadius,
    minimumOrder:
      delivery.minimumOrderAmount ?? fallbackDetails.minimumOrderAmount,
    deliveryCharge: delivery.deliveryCharge,
    freeDeliveryAbove: delivery.freeDeliveryAbove,
    sameDayDelivery: delivery.sameDayDelivery,
    expressDelivery: delivery.expressDelivery,
    pickupEnabled: delivery.pickupEnabled,
    deliveryEnabled: delivery.deliveryEnabled,
    license: store.pharmacyLicenseNumber || fallbackDetails.license,
    drugLicenseNumber: store.drugLicenseNumber,
    fssaiNumber: store.fssaiNumber,
    gstNumber: store.gstNumber,
    licenseExpiryDate: store.licenseExpiryDate,
    verified: store.isVerified === true,
  };
  const navigationRecords = recordsFromConfiguration(
    configuration.navigationRecords,
  );
  const policyRecords = recordsFromConfiguration(
    configuration.policyRecords,
  ).filter((record) => record.active !== false);
  const socialLinks = recordsFromConfiguration(configuration.social);
  const sectionRecords = recordsFromConfiguration(
    configuration.sectionRecords,
  ).filter((record) => record.active !== false);
  const configuredOffers = [...sectionRecords, ...homepageSections]
    .filter((record) =>
      /offer|promotion|discount/i.test(record.sectionType || ""),
    )
    .sort((left, right) => (left.displayOrder || 0) - (right.displayOrder || 0))
    .map((record) => ({
      title: record.title,
      subtitle: record.subtitle || record.content,
      // An offer section's typed code is no longer shown: codes do not work until R3 (plan R0, P4).
      color:
        parseConfiguration(record.configuration).color || brand.theme.primary,
    }))
    .filter((offer) => offer.title);
  const pageRecords = recordsFromConfiguration(
    configuration.pageRecords,
  ).filter((record) => record.published !== false);

  const content = {
    navigation: navigationRecords,
    policies: policyRecords,
    socialLinks,
    sections: sectionRecords,
    pages: pageRecords,
    pageSections: recordsFromConfiguration(configuration.pageSections).filter(
      (record) => record.active !== false,
    ),
    homepageSections,
    offers: configuredOffers,
    payment,
    delivery,
    deliveryZones,
    hasBackendConfiguration: Boolean(
      configuration.theme || configuration.merchant,
    ),
  };

  return {
    store: {
      // The input is a NormalizedStore from the store service, with its configuration.
      ...(store as NormalizedStore & { raw?: NormalizedStore["raw"] }),
      name: (merchant.name || store.name) as string,
      hours,
      /** Every saved day of the week, for open-now and the weekly table (customer frontend 6.7). */
      hoursList: configuration.hours || [],
      logoUrl,
      content,
      minOrder: details.minimumOrder ?? null,
      deliveryFee: details.deliveryCharge,
      freeDeliveryAbove: details.freeDeliveryAbove,
      lowStockThreshold: (merchant.lowStockThreshold as number | null | undefined) ?? null,
    },
    brand,
    details,
  };
}

export type StoreExperience = ReturnType<typeof buildStoreExperience>;

// Names for the parts the store pages pass around (plan module 7.6).
export type StoreTheme = StoreExperience["brand"]["theme"];
export type StoreBrand = StoreExperience["brand"];
export type StoreInfo = StoreExperience["store"];
export type StoreDetails = StoreExperience["details"];
export type StoreContent = StoreInfo["content"];
