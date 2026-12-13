import api, { fixImageUrl } from "@/lib/api";

// GET /api/v1/merchant/store/{code}/details
// Public store profile plus its storefront configuration (theme, SEO, hours,
// delivery, pages, ...) in one call. Returns null when the backend answers 404
// (unknown store code), so callers can show a not-found page. Any other error
// (backend down, 5xx) is rethrown: it must not be reported as "store not found".
export async function getStore(code: string) {
  if (!code) return null;
  let payload;
  try {
    const { data } = await api.get(
      `/api/v1/merchant/store/${encodeURIComponent(code)}/details`,
    );
    payload = data;
  } catch (error) {
    if (error?.status === 404) return null;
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
function normalizeStoreDetailsConfiguration(payload) {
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

const asArray = (value) => (Array.isArray(value) ? value : []);

// Jackson may serialise java.time.LocalTime as [hour, minute] or "HH:mm:ss".
function formatLocalTime(value) {
  if (Array.isArray(value)) {
    const [hour = 0, minute = 0] = value;
    return `${String(hour).padStart(2, "0")}:${String(minute).padStart(2, "0")}`;
  }
  return value || null;
}

function normalizeImageFields(record, fields) {
  if (!record) return record;
  return fields.reduce(
    (normalized, field) => ({
      ...normalized,
      [field]: fixImageUrl(normalized[field]),
    }),
    record,
  );
}

export async function getNearbyStores(
  latitude: number,
  longitude: number,
  count = 10,
  page = 0,
) {
  const { data } = await api.get("/api/v1/nearbyStore", {
    params: { count, latitude, longitude, page },
  });

  const stores = Array.isArray(data)
    ? data
    : Array.isArray(data?.content)
      ? data.content
      : Array.isArray(data?.stores)
        ? data.stores
        : Array.isArray(data?.items)
          ? data.items
          : Array.isArray(data?.data)
            ? data.data
            : [];

  return stores.map(normalizeStore).filter(Boolean);
}

//http://localhost:8080/api/v1/private/stores?count=10&page=0

// GET /api/v1/private/stores  -- requires admin auth, may fail for customers
// Alternative: we know DEFAULT is the only public store.
// TODO: Backend has no public 'nearby pharmacies' endpoint — we fall back to mock list merged with live store.
export async function listStores() {
  try {
    const { data } = await api.get("/api/v1/private/stores");
    const arr = Array.isArray(data) ? data : data?.data || data?.stores || [];
    return arr.map(normalizeStore);
  } catch {
    return [];
  }
}

export function normalizeStore(s) {
  if (!s) return null;
  const merchant = s.merchantStore || s;
  const addr = merchant.address || {};
  const storeCode = merchant.code || merchant.storeCode || s.code || s.storeCode;
  // A store without a code cannot be addressed; never invent a DEFAULT one.
  if (!storeCode) return null;
  const storeName = merchant.name || merchant.storeName || s.name || s.storeName;
  const logoUrl = fixImageUrl(
    merchant?.logo?.path || merchant.storeLogo || s?.logo?.path || s.storeLogo,
  );
  const coverImageUrl = fixImageUrl(merchant.coverImageUrl || s.coverImageUrl);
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
    email: merchant.email || merchant.storeEmail,
    phone: merchant.phone || merchant.storePhone,
    currency: merchant.currency,
    inBusinessSince: merchant.inBusinessSince,
    address: [
      addr.address || merchant.storeAddress,
      addr.city || merchant.storeCity,
      addr.stateProvince || merchant.storeStateProv,
      addr.postalCode || merchant.storePostalCode,
    ]
      .filter(Boolean)
      .join(", "),
    description: merchant.description || merchant.storeDescription,
    shortDescription: merchant.shortDescription || merchant.storeShortDescription,
    acceptingOrders: merchant.acceptingOrders !== false,
    isVerified: merchant.isVerified,
    isFeatured: merchant.isFeatured,
    latitude: merchant.latitude,
    longitude: merchant.longitude,
    googlePlaceId: merchant.googlePlaceId,
    supportEmail: merchant.supportEmail,
    whatsappNumber: merchant.whatsappNumber,
    pharmacyLicenseNumber: merchant.pharmacyLicenseNumber,
    gstNumber: merchant.gstNumber,
    drugLicenseNumber: merchant.drugLicenseNumber,
    licenseExpiryDate: merchant.licenseExpiryDate,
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
    raw: merchant,
  };
}
