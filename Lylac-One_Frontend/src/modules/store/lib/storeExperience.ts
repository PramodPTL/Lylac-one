// Turns a store (with its configuration from the details endpoint) into what the
// store pages draw: brand, theme, details and content. Moved out of
// StoreStorefront so every page under /[storeSlug] shares it (plan module 4.2).

import { readableTextOn } from "@/lib/color";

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

function recordsFromConfiguration(value: unknown) {
  if (Array.isArray(value)) return value;
  if (!value) return [];
  if (typeof value === "string")
    return recordsFromConfiguration(parseConfiguration(value));
  if (Array.isArray((value as any).data)) return (value as any).data;
  if (Array.isArray((value as any).items)) return (value as any).items;
  return [];
}

function formatBusinessHours(hours: any[], fallback: string | null): string | null {
  const openHours = (Array.isArray(hours) ? hours : []).filter(
    (entry) => !entry.closed,
  );
  if (!openHours.length) return hours?.length ? "Closed" : fallback;
  if (openHours.some((entry) => entry.twentyFourHours)) return "Open 24 hours";
  const first = openHours[0];
  const formatTime = (value: string) => {
    if (!value) return "";
    const [hour, minute] = value.split(":").map(Number);
    if (!Number.isFinite(hour)) return value;
    const suffix = hour >= 12 ? "PM" : "AM";
    const displayHour = hour % 12 || 12;
    return `${displayHour}${minute ? `:${String(minute).padStart(2, "0")}` : ""} ${suffix}`;
  };
  const openingTime = formatTime(first.openingTime);
  const closingTime = formatTime(first.closingTime);
  return openingTime && closingTime
    ? `${openingTime} - ${closingTime}`
    : fallback;
}

export function buildStoreExperience(store: any) {
  const configuration = store.configuration || {};
  const merchant = configuration.merchant || store.raw || {};
  // Only what the store itself has set: no sample pharmacy, photos or numbers
  // stand in for missing data (plan module 4.6).
  const fallbackBrand = {
    slogan: store.shortDescription || `Welcome to ${store.name}`,
    tagline:
      store.description || `Shop healthcare essentials from ${store.name}.`,
    yearsInBusiness: 0,
    established: merchant.inBusinessSince
      ? new Date(merchant.inBusinessSince).getFullYear()
      : null,
    licenseNo: store.pharmacyLicenseNumber || "",
    ownerName: store.name,
    ownerTitle: "Pharmacy Team",
    ownerImage: store.image || null,
    contact: store.phone || "",
    whatsapp: store.whatsappNumber || "",
    banner: null as string | null,
    heroImage: null as string | null,
    whyChoose: [] as any[],
    theme: DEFAULT_STORE_THEME,
  };
  const fallbackDetails = {
    description:
      store.description || `Learn more about ${store.name} and its services.`,
    avgDelivery: "at checkout",
    deliveryRadius: "Not specified",
    paymentOptions: "Contact store",
    minimumOrderAmount: null as number | null,
    license: store.pharmacyLicenseNumber || "",
  };
  const gatewayTheme = configuration.theme || {};
  const delivery = configuration.delivery || {};
  const payment = configuration.payment || {};
  const themeConfiguration = parseConfiguration(gatewayTheme.configuration);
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
    themeConfiguration.primaryColor ||
    fallbackBrand.theme.primary;
  const secondary =
    gatewayTheme.secondaryColor ||
    themeConfiguration.secondaryColor ||
    fallbackBrand.theme.secondary;
  const accent =
    gatewayTheme.accentColor ||
    themeConfiguration.accentColor ||
    fallbackBrand.theme.accent;
  const background =
    gatewayTheme.backgroundColor ||
    themeConfiguration.backgroundColor ||
    "#FFFFFF";
  const textColor =
    gatewayTheme.textColor ||
    themeConfiguration.textColor ||
    fallbackBrand.theme.dark;
  const font =
    gatewayTheme.fontFamily ||
    themeConfiguration.fontFamily ||
    fallbackBrand.theme.font;
  const logoUrl = gatewayTheme.logoUrl || store.logoUrl;
  const hours = formatBusinessHours(
    configuration.hours || [],
    store.hours ?? null,
  );
  const yearsInBusiness = merchant.inBusinessSince
    ? Math.max(
        0,
        new Date().getFullYear() -
          new Date(merchant.inBusinessSince).getFullYear(),
      )
    : fallbackBrand.yearsInBusiness;
  const paymentOptions = [
    payment.codEnabled && "COD",
    payment.onlinePaymentEnabled && "Cards",
    payment.upiEnabled && "UPI",
  ]
    .filter(Boolean)
    .join(", ");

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
      font,
      borderRadius:
        gatewayTheme.borderRadius || themeConfiguration.borderRadius || "12px",
      buttonStyle: gatewayTheme.buttonStyle || themeConfiguration.buttonStyle,
      cardStyle: gatewayTheme.cardStyle || themeConfiguration.cardStyle,
      headerStyle: gatewayTheme.headerStyle || themeConfiguration.headerStyle,
      footerStyle: gatewayTheme.footerStyle || themeConfiguration.footerStyle,
      hero: `linear-gradient(135deg, ${primary} 0%, ${secondary} 100%)`,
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
      ? `${delivery.estimatedDeliveryMin}-${delivery.estimatedDeliveryMax} min`
      : delivery.estimatedDeliveryMin != null
        ? `${delivery.estimatedDeliveryMin} min`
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
        ? `${delivery.deliveryRadiusKm} km`
        : deliveryZones.length
          ? `${deliveryZones.length} delivery zones`
          : fallbackDetails.deliveryRadius,
    minimumOrder:
      delivery.minimumOrderAmount ?? fallbackDetails.minimumOrderAmount,
    deliveryCharge: delivery.deliveryCharge,
    freeDeliveryAbove: delivery.freeDeliveryAbove,
    sameDayDelivery: delivery.sameDayDelivery,
    expressDelivery: delivery.expressDelivery,
    pickupEnabled: delivery.pickupEnabled,
    deliveryEnabled: delivery.deliveryEnabled,
    paymentOptions: paymentOptions || fallbackDetails.paymentOptions,
    license: store.pharmacyLicenseNumber || fallbackDetails.license,
    drugLicenseNumber: store.drugLicenseNumber,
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
      code: parseConfiguration(record.configuration).code,
      color:
        parseConfiguration(record.configuration).color || brand.theme.primary,
    }))
    .filter((offer) => offer.title);
  const pageRecords = recordsFromConfiguration(
    configuration.pageRecords,
  ).filter((record) => record.published !== false);

  return {
    store: {
      ...store,
      name: merchant.name || store.name,
      hours,
      logoUrl,
      content: {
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
      },
      minOrder: details.minimumOrder ?? null,
      deliveryFee: details.deliveryCharge,
      freeDeliveryAbove: details.freeDeliveryAbove,
    },
    brand,
    details,
  };
}

export type StoreExperience = ReturnType<typeof buildStoreExperience>;
