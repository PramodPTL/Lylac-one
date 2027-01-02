import api, { fixImageUrl, isApiError } from "@/lib/api";
import { isStoreSlug, normalizeStoreSlug } from "@/lib/storeSlug";
import { assetUrl } from "@/modules/store/lib/typedLink";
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
import { msg } from "@/i18n/translate";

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

// GET /api/v1/store/slug/{slug}, then the store's details.
// The slug in /<store-slug> (ADR 0006, ADR 0009) names the store; the code it resolves to is
// what every other API call takes. Returns null for a slug no store has, without a call
// when it cannot be one (a reserved word or a bad shape). Other errors are rethrown.
export async function getStoreBySlug(segment: string): Promise<StoreWithConfiguration | null> {
  const slug = normalizeStoreSlug(segment);
  if (!isStoreSlug(slug)) return null;
  let code: string | null | undefined;
  try {
    const { data } = await api.get<ReadableMerchantStore>(`/api/v1/store/slug/${encodeURIComponent(slug)}`);
    code = data?.code;
  } catch (error) {
    if (isApiError(error) && error.status === 404) return null;
    throw error;
  }
  return code ? getStore(code) : null;
}

// Map ReadableMerchantStoreDetails onto the configuration shape that
// buildStoreExperience (modules/store/lib/storeExperience.ts) reads.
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

/** The admin saves an uploaded picture as a path on the API host ("/static/files/..."), so it gets that host. */
function storePicture(value: string | null | undefined): string | null {
  return assetUrl(value) ?? fixImageUrl(value);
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
      [field]: storePicture(normalized[field] as string | null | undefined),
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

export interface NearbyStorePage {
  stores: NormalizedStore[];
  total: number;
  totalPages: number;
}

// GET /api/v1/nearbyStore?latitude&longitude&page&count&q&sort : one page of the pharmacies within
// 10 km (ADR 0050), nearest first or by name, with the totals.
export async function getNearbyStorePage(
  latitude: number,
  longitude: number,
  { page = 0, count = 20, q, sort }: { page?: number; count?: number; q?: string; sort?: "distance" | "name" } = {},
): Promise<NearbyStorePage> {
  const params: Record<string, string | number> = { latitude, longitude, page, count };
  if (q?.trim()) params.q = q.trim();
  if (sort === "name") params.sort = "name";
  const { data } = await api.get<ReadableMerchantStoreList>("/api/v1/nearbyStore", { params });
  return { stores: normalizeStores(data?.data), total: data?.recordsTotal ?? 0, totalPages: data?.totalPages ?? 0 };
}

function normalizeStores(list: ReadableMerchantStore[] | null | undefined): NormalizedStore[] {
  return asArray(list)
    .map(normalizeStore)
    .filter((store): store is NormalizedStore => store !== null);
}

//http://localhost:8080/api/v1/private/stores?count=10&page=0

export interface NormalizedStore {
  id: string;
  slug: string;
  code: string;
  name: string;
  logo: string;
  logoUrl: string | null;
  coverImageUrl: string | null;
  /** Cover image, else logo, else null: no stock photo stands in for a pharmacy. */
  image: string | null;
  email: string | null | undefined;
  phone: string | null | undefined;
  currency: string | null | undefined;
  inBusinessSince: string | null | undefined;
  address: string;
  description: string | undefined;
  shortDescription: string | undefined;
  acceptingOrders: boolean;
  isVerified: boolean;
  isFeatured: boolean;
  latitude: number | undefined;
  longitude: number | undefined;
  googlePlaceId: string | undefined;
  supportEmail: string | undefined;
  whatsappNumber: string | undefined;
  pharmacyLicenseNumber: string | undefined;
  gstNumber: string | undefined;
  drugLicenseNumber: string | undefined;
  fssaiNumber: string | undefined;
  licenseExpiryDate: string | undefined;
  isLive: boolean;
  // The backend has no ratings, reviews, delivery estimate, discount or category list per
  // store, and opening hours come from the store configuration. These stay null until a
  // real source exists (ADR 0014); screens show nothing for a null value.
  rating: number | null;
  reviews: number | null;
  distance: string | null;
  deliveryTime: string | null;
  isOpen: boolean | null;
  freeDelivery: boolean | null;
  minOrder: number | null;
  discount: string | null;
  categories: string[];
  hours: string | null;
  raw: ReadableMerchantStore;
}

const text = (value: string | null | undefined): string | undefined =>
  value && value.trim() ? value : undefined;

const coordinate = (value: number | string | null | undefined): number | undefined => {
  if (value === null || value === undefined || value === "") return undefined;
  const parsed = typeof value === "number" ? value : Number(value);
  return Number.isFinite(parsed) ? parsed : undefined;
};

// Maps ReadableMerchantStore, including its profile (description, cover image, contact
// channels, location, licences), to what the screens use. Nothing is invented: a field
// the store has not filled in stays empty.
export function normalizeStore(s: ReadableMerchantStore | null | undefined): NormalizedStore | null {
  if (!s) return null;
  const addr = s.address || {};
  const storeCode = s.code;
  // A store without a code cannot be addressed; never invent a DEFAULT one.
  if (!storeCode) return null;
  const profile = s.profile || {};
  const storeName = s.name;
  const logoUrl = fixImageUrl(s.logo?.path || s.logo?.imageUrl);
  const coverImageUrl = storePicture(profile.coverImageUrl);
  return {
    id: `live-${storeCode}`,
    // The store's web address name (ADR 0006); a store without one falls back to its code.
    slug: text(profile.slug)?.toLowerCase() || storeCode.toLowerCase(),
    code: storeCode,
    name: storeName || msg("Store"),
    logo: (storeName || "S").charAt(0).toUpperCase(),
    logoUrl,
    coverImageUrl,
    image: coverImageUrl || logoUrl || null,
    email: s.email,
    phone: s.phone,
    currency: s.currency,
    inBusinessSince: s.inBusinessSince,
    address: [addr.address, addr.city, addr.stateProvince, addr.postalCode]
      .filter(Boolean)
      .join(", "),
    description: text(profile.description),
    shortDescription: text(profile.shortDescription),
    acceptingOrders: profile.acceptingOrders !== false,
    isVerified: profile.verified === true,
    isFeatured: profile.featured === true,
    latitude: coordinate(profile.latitude),
    longitude: coordinate(profile.longitude),
    googlePlaceId: text(profile.googlePlaceId),
    supportEmail: text(profile.supportEmail),
    whatsappNumber: text(profile.whatsappNumber),
    pharmacyLicenseNumber: text(profile.pharmacyLicenseNumber),
    gstNumber: text(profile.gstNumber),
    drugLicenseNumber: text(profile.drugLicenseNumber),
    fssaiNumber: text(profile.fssaiNumber),
    licenseExpiryDate: text(profile.licenseExpiryDate),
    isLive: true,
    rating: null,
    reviews: null,
    distance: null,
    deliveryTime: null,
    isOpen: null,
    freeDelivery: null,
    minOrder: null,
    discount: null,
    categories: [],
    hours: null,
    raw: s,
  };
}
