import api, { fixImageUrl, isApiError } from "@/lib/api";
import type {
  BusinessHoursDetails,
  DeliveryConfigDetails,
  DeliveryZoneDetails,
  LocalTimeJson,
  NavigationDetails,
  PageDetails,
  PaymentConfigDetails,
  PolicyDetails,
  ReadableMerchantStore,
  ReadableMerchantStoreDetails,
  ReadableMerchantStoreList,
  SectionDetails,
  SeoConfigDetails,
  SocialLinkDetails,
  ThemeConfigDetails,
} from "@/types/api";

export interface StoreConfiguration {
  merchant: ReadableMerchantStoreDetails;
  theme: ThemeConfigDetails | null;
  seo: SeoConfigDetails | null | undefined;
  delivery: DeliveryConfigDetails | null;
  deliveryZonesRecords: DeliveryZoneDetails[];
  payment: PaymentConfigDetails | null;
  navigationRecords: NavigationDetails[];
  homepageSections: SectionDetails[];
  pageRecords: PageDetails[];
  pageSections: SectionDetails[];
  social: SocialLinkDetails[];
  policyRecords: PolicyDetails[];
  hours: (Omit<BusinessHoursDetails, "openingTime" | "closingTime"> & {
    openingTime: string | null;
    closingTime: string | null;
  })[];
  sectionRecords: never[];
}

export type StoreWithConfiguration = NormalizedStore & {
  merchantId: number | undefined;
  configuration: StoreConfiguration;
};

// GET /api/v1/merchant/store/{code}/details
// Public store profile plus its storefront configuration (theme, SEO, hours,
// delivery, pages, ...) in one call. Returns null when the backend answers 404
// (unknown store code), so callers can show a not-found page. Any other error
// (backend down, 5xx) is rethrown: it must not be reported as "store not found".
export async function getStore(code: string): Promise<StoreWithConfiguration | null> {
  if (!code) return null;
  let payload: ReadableMerchantStoreDetails;
  try {
    const { data } = await api.get<ReadableMerchantStoreDetails>(
      `/api/v1/merchant/store/${encodeURIComponent(code)}/details`,
    );
    payload = data;
  } catch (error) {
    if (isApiError(error) && error.status === 404) return null;
    throw error;
  }
  const store = normalizeStore(payload);
  if (!store) return null;
  return {
    ...store,
    merchantId: payload.id,
    configuration: normalizeStoreDetailsConfiguration(payload),
  };
}

// Map ReadableMerchantStoreDetails onto the configuration shape that
// StoreStorefront.buildStoreExperience reads.
function normalizeStoreDetailsConfiguration(payload: ReadableMerchantStoreDetails): StoreConfiguration {
  const pages = asArray(payload.pages);
  return {
    merchant: payload,
    theme: payload.themeConfig || null,
    seo: normalizeImageFields(payload.seoConfig, ["ogImage"]),
    delivery: payload.deliveryConfig || null,
    deliveryZonesRecords: asArray(payload.deliveryZones),
    payment: payload.paymentConfig || null,
    navigationRecords: asArray(payload.navigations),
    homepageSections: asArray(payload.homepageSections).map((section) =>
      normalizeImageFields(section, ["imageUrl"]),
    ),
    pageRecords: pages,
    pageSections: pages
      .flatMap((page) => asArray(page.sections))
      .map((section) => normalizeImageFields(section, ["imageUrl"])),
    social: asArray(payload.socialLinks),
    policyRecords: asArray(payload.policies),
    hours: asArray(payload.businessHours).map((entry) => ({
      ...entry,
      openingTime: formatLocalTime(entry.openingTime),
      closingTime: formatLocalTime(entry.closingTime),
    })),
    sectionRecords: [],
  };
}

function asArray<T>(value: T[] | null | undefined): T[] {
  return Array.isArray(value) ? value : [];
}

// Jackson may serialise java.time.LocalTime as [hour, minute] or "HH:mm:ss".
function formatLocalTime(value: LocalTimeJson | undefined): string | null {
  if (Array.isArray(value)) {
    const [hour = 0, minute = 0] = value;
    return `${String(hour).padStart(2, "0")}:${String(minute).padStart(2, "0")}`;
  }
  return value || null;
}

function normalizeImageFields<T extends object, K extends keyof T>(
  record: T,
  fields: K[],
): T;
function normalizeImageFields<T extends object, K extends keyof T>(
  record: T | null | undefined,
  fields: K[],
): T | null | undefined;
function normalizeImageFields<T extends object, K extends keyof T>(
  record: T | null | undefined,
  fields: K[],
): T | null | undefined {
  if (!record) return record;
  return fields.reduce<T>(
    (normalized, field) => ({
      ...normalized,
      [field]: fixImageUrl(normalized[field] as string | null | undefined),
    }),
    record,
  );
}

export async function getNearbyStores(
  latitude: number,
  longitude: number,
  count = 10,
  page = 0,
): Promise<NormalizedStore[]> {
  // Response: ReadableMerchantStoreList { data: ReadableMerchantStore[] }
  const { data } = await api.get<ReadableMerchantStoreList>("/api/v1/nearbyStore", {
    params: { count, latitude, longitude, page },
  });
  return normalizeStores(data?.data);
}

function normalizeStores(list: ReadableMerchantStore[] | null | undefined): NormalizedStore[] {
  return asArray(list)
    .map(normalizeStore)
    .filter((store): store is NormalizedStore => store !== null);
}

//http://localhost:8080/api/v1/private/stores?count=10&page=0

// GET /api/v1/private/stores  -- requires admin auth, may fail for customers
// Alternative: we know DEFAULT is the only public store.
// TODO: Backend has no public 'nearby pharmacies' endpoint — we fall back to mock list merged with live store.
export async function listStores(): Promise<NormalizedStore[]> {
  try {
    const { data } = await api.get<ReadableMerchantStoreList>("/api/v1/private/stores");
    return normalizeStores(data?.data);
  } catch {
    return [];
  }
}

export interface NormalizedStore {
  id: string;
  slug: string;
  code: string;
  name: string;
  logo: string;
  logoUrl: string | null;
  coverImageUrl: string | null;
  image: string;
  email: string | null | undefined;
  phone: string | null | undefined;
  currency: string | null | undefined;
  inBusinessSince: string | null | undefined;
  address: string;
  description: string | undefined;
  shortDescription: string | undefined;
  acceptingOrders: boolean;
  isVerified: boolean | undefined;
  isFeatured: boolean | undefined;
  latitude: number | undefined;
  longitude: number | undefined;
  googlePlaceId: string | undefined;
  supportEmail: string | undefined;
  whatsappNumber: string | undefined;
  pharmacyLicenseNumber: string | undefined;
  gstNumber: string | undefined;
  drugLicenseNumber: string | undefined;
  licenseExpiryDate: string | undefined;
  isLive: boolean;
  rating: number;
  reviews: number;
  distance: string;
  deliveryTime: string;
  isOpen: boolean;
  freeDelivery: boolean;
  minOrder: number;
  discount: string;
  categories: string[];
  hours: string;
  raw: ReadableMerchantStore;
}

// ReadableMerchantStore carries code, name, contact, currency, address and logo only.
// The pharmacy profile fields (cover image, description, verification, licences, GST,
// coordinates, accepting orders) exist on the MerchantStore entity but are not in the
// public DTO yet, so they stay undefined here, as they always were; the older
// merchantStore/storeName/storeLogo/store* fallbacks matched no backend response.
export function normalizeStore(s: ReadableMerchantStore | null | undefined): NormalizedStore | null {
  if (!s) return null;
  const addr = s.address || {};
  const storeCode = s.code;
  // A store without a code cannot be addressed; never invent a DEFAULT one.
  if (!storeCode) return null;
  const storeName = s.name;
  const logoUrl = fixImageUrl(s.logo?.imageUrl);
  const coverImageUrl: string | null = null;
  return {
    id: `live-${storeCode}`,
    slug: storeCode.toLowerCase(),
    code: storeCode,
    name: storeName || "Store",
    logo: (storeName || "S").charAt(0).toUpperCase(),
    logoUrl,
    coverImageUrl,
    image:
      coverImageUrl ||
      logoUrl ||
      "https://images.pexels.com/photos/32116001/pexels-photo-32116001.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=650&w=940",
    email: s.email,
    phone: s.phone,
    currency: s.currency,
    inBusinessSince: s.inBusinessSince,
    address: [addr.address, addr.city, addr.stateProvince, addr.postalCode]
      .filter(Boolean)
      .join(", "),
    description: undefined,
    shortDescription: undefined,
    acceptingOrders: true,
    isVerified: undefined,
    isFeatured: undefined,
    latitude: undefined,
    longitude: undefined,
    googlePlaceId: undefined,
    supportEmail: undefined,
    whatsappNumber: undefined,
    pharmacyLicenseNumber: undefined,
    gstNumber: undefined,
    drugLicenseNumber: undefined,
    licenseExpiryDate: undefined,
    isLive: true,
    // Fields we don't get from backend — sensible defaults so cards render:
    rating: 4.7,
    reviews: 320,
    distance: "— km",
    deliveryTime: "30 min",
    isOpen: true,
    freeDelivery: true,
    minOrder: 99,
    discount: "15% OFF",
    categories: ["Medicines", "OTC", "Wellness"],
    hours: "9 AM - 10 PM",
    raw: s,
  };
}
