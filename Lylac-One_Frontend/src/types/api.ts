/**
 * Lylac-One: response and request shapes of the backend endpoints the storefront calls.
 *
 * Each type mirrors an sm-shop-model class (named in its comment), checked against the Java
 * source. Only the fields the storefront reads or sends are listed. Every field is optional
 * or nullable because Jackson omits nothing but the backend leaves many values null.
 * Java BigDecimal, Long and int arrive as JSON numbers.
 *
 * When a backend DTO changes, update its type here; the whole app compiles under strict
 * TypeScript (npm run typecheck), so a field read that no longer exists fails the check.
 */

/** com.salesmanager.shop.model.entity.ReadableList */
export interface ReadableList {
  totalPages?: number;
  number?: number;
  recordsTotal?: number;
  recordsFiltered?: number;
}

/** com.salesmanager.shop.model.entity.ReadableEntityList<T> */
export interface ReadableEntityList<T> extends ReadableList {
  items?: T[] | null;
}

/** com.salesmanager.shop.model.catalog.NamedEntity (product, category, manufacturer descriptions) */
export interface NamedEntityDescription {
  id?: number | null;
  language?: string | null;
  name?: string | null;
  description?: string | null;
  friendlyUrl?: string | null;
  keyWords?: string | null;
  highlights?: string | null;
  metaDescription?: string | null;
  title?: string | null;
}

/** com.salesmanager.shop.model.content.ReadableImage: a store logo. The API sends `path`. */
export interface ReadableStoreImage {
  name?: string | null;
  path?: string | null;
  imageUrl?: string | null;
}

/** com.salesmanager.shop.model.catalog.product.ReadableImage */
export interface ReadableImage {
  id?: number | null;
  imageName?: string | null;
  imageUrl?: string | null;
  externalUrl?: string | null;
  defaultImage?: boolean;
  order?: number;
}

/** com.salesmanager.shop.model.catalog.manufacturer.ReadableManufacturer */
export interface ReadableManufacturer {
  id?: number | null;
  code?: string | null;
  order?: number;
  description?: NamedEntityDescription | null;
  /** The logo's path on the API host (storefront plan R1). */
  image?: string | null;
}

/** com.salesmanager.shop.model.catalog.manufacturer.ReadableManufacturerList */
export interface ReadableManufacturerList extends ReadableList {
  manufacturers?: ReadableManufacturer[] | null;
}

/** com.salesmanager.shop.model.catalog.category.ReadableCategory */
export interface ReadableCategory {
  id?: number | null;
  code?: string | null;
  description?: NamedEntityDescription | null;
  productCount?: number;
  store?: string | null;
  visible?: boolean;
  featured?: boolean;
  children?: ReadableCategory[] | null;
  /** The category's picture as a path on the API host (storefront plan R1). */
  image?: string | null;
  /** The parent category, when the category sits under another. */
  parent?: { id?: number | null; code?: string | null } | null;
}

/** com.salesmanager.shop.model.catalog.category.ReadableCategoryList */
export interface ReadableCategoryList extends ReadableList {
  categories?: ReadableCategory[] | null;
}

/** com.salesmanager.shop.model.catalog.product.ReadableProduct (and its ProductEntity / Product parents) */
export interface ReadableProduct {
  id?: number | null;
  sku?: string | null;
  description?: NamedEntityDescription | null;
  /** Display string with currency, for example "₹120.00". */
  finalPrice?: string | null;
  /** Display string with currency; set only when the product is discounted. */
  originalPrice?: string | null;
  discounted?: boolean;
  price?: number | null;
  quantity?: number;
  available?: boolean;
  visible?: boolean;
  canBePurchased?: boolean;
  rating?: number | null;
  ratingCount?: number;
  image?: ReadableImage | null;
  images?: ReadableImage[] | null;
  manufacturer?: ReadableManufacturer | null;
  categories?: ReadableCategory[] | null;
  /** Pharmacy details (ADR 0021); left out when the store has saved none for the product. */
  pharmacy?: ReadablePharmacyProduct | null;
  /** What the price and quantity are for (units plan, phase 5); left out without unit setup. */
  soldAs?: ReadableSoldAs | null;
  /** Size and weight; zero when the store set none. Units follow the store's settings. */
  productSpecifications?: {
    height?: number | null;
    weight?: number | null;
    length?: number | null;
    width?: number | null;
    model?: string | null;
    dimensionUnitOfMeasure?: string | null;
    weightUnitOfMeasure?: string | null;
  } | null;
  /** The store's product properties (name and value). */
  properties?: {
    code?: string | null;
    property?: { name?: string | null; code?: string | null } | null;
    propertyValue?: { name?: string | null; code?: string | null; values?: { name?: string | null }[] | null } | null;
  }[] | null;
}

/**
 * com.salesmanager.shop.model.catalog.product.ReadableSoldAs (units plan, phase 5): the price and the quantity a
 * shopper picks are for one `unit` (STRIP) holding `factor` `baseUnit` (12 TABLET); `contentQuantity` and
 * `contentUnit` describe one base unit (10 ML). Left out for a product without unit setup.
 */
export interface ReadableSoldAs {
  unit?: string | null;
  factor?: number | null;
  baseUnit?: string | null;
  contentQuantity?: number | null;
  contentUnit?: string | null;
}

/** com.salesmanager.shop.model.catalog.product.pharmacy.ReadablePharmacyProduct (ADR 0021) */
export interface ReadablePharmacyProduct {
  productId?: number | null;
  prescriptionRequired?: boolean;
  /** A code from the store's schedule list, for example "H1"; null when none is set. */
  drugSchedule?: string | null;
  composition?: string | null;
  hsnCode?: string | null;
  /** Percentage, for example 12. */
  gstRate?: number | null;
}

/** com.salesmanager.shop.model.catalog.product.ReadableProductList */
export interface ReadableProductList extends ReadableList {
  products?: ReadableProduct[] | null;
}

/** com.salesmanager.shop.model.catalog.ReadableSearchProductList (POST /api/v1/search) */
export interface ReadableSearchProductList {
  products?: ReadableProduct[] | null;
  count?: number;
}

/** com.salesmanager.shop.model.entity.ValueList (POST /api/v1/search/autocomplete) */
export interface ValueList {
  values?: string[] | null;
}

/**
 * com.salesmanager.shop.model.catalog.product.ReadablePublicReview (GET /api/v1/product/{id}/reviews).
 * Safe fields only: no email, phone, address, sign-in name or last name (storefront plan R0).
 */
export interface ReadablePublicReview {
  id?: number | null;
  rating?: number | null;
  text?: string | null;
  /** yyyy-MM */
  month?: string | null;
  firstName?: string | null;
  verified?: boolean;
  edited?: boolean;
  reply?: string | null;
  repliedAt?: string | null;
}

/** com.salesmanager.shop.model.customer.address.Address (also ReadableAddress) */
export interface Address {
  firstName?: string | null;
  lastName?: string | null;
  company?: string | null;
  phone?: string | null;
  address?: string | null;
  city?: string | null;
  stateProvince?: string | null;
  zone?: string | null;
  country?: string | null;
  postalCode?: string | null;
  countryCode?: string | null;
  latitude?: string | null;
  longitude?: string | null;
  billingAddress?: boolean;
}

/** com.salesmanager.shop.model.customer.ReadableCustomer (GET /api/v1/auth/customer/profile) */
export interface ReadableCustomer {
  id?: number | null;
  userName?: string | null;
  emailAddress?: string | null;
  firstName?: string | null;
  lastName?: string | null;
  gender?: string | null;
  language?: string | null;
  storeCode?: string | null;
  billing?: Address | null;
  delivery?: Address | null;
}

/** com.salesmanager.shop.model.customer.PersistableCustomer (POST /api/v1/customer/register body) */
export interface PersistableCustomer {
  userName?: string;
  emailAddress?: string;
  firstName?: string;
  lastName?: string;
  password?: string;
  repeatPassword?: string;
  gender?: string;
  language?: string;
  storeCode?: string;
  billing?: Address;
  delivery?: Address;
}

/** com.salesmanager.shop.store.security.AuthenticationResponse (login, register, refresh) */
export interface AuthenticationResponse {
  id?: number | null;
  /** Null in a cookie session (ADR 0024): the token is in the httpOnly cookie. */
  token?: string | null;
  /** Cookie session only: sent as X-CSRF-Token on calls that change data. */
  csrfToken?: string | null;
  /** Cookie session only: when the session ends, in epoch milliseconds. */
  expires?: number | null;
}

/** com.salesmanager.shop.model.store.ReadableMerchantStore (and MerchantStoreEntity) */
export interface ReadableMerchantStore {
  id?: number;
  code?: string | null;
  name?: string | null;
  email?: string | null;
  phone?: string | null;
  currency?: string | null;
  inBusinessSince?: string | null;
  defaultLanguage?: string | null;
  retailer?: boolean;
  address?: Address | null;
  logo?: ReadableStoreImage | null;
  profile?: ReadableStoreProfile | null;
}

/**
 * com.salesmanager.shop.model.store.ReadableStoreProfile: the pharmacy's own public profile.
 * verified, featured and status are set by the platform. licenseExpiryDate is yyyy-MM-dd.
 */
export interface ReadableStoreProfile {
  slug?: string | null;
  description?: string | null;
  shortDescription?: string | null;
  coverImageUrl?: string | null;
  faviconUrl?: string | null;
  acceptingOrders?: boolean | null;
  latitude?: number | null;
  longitude?: number | null;
  googlePlaceId?: string | null;
  supportEmail?: string | null;
  whatsappNumber?: string | null;
  pharmacyLicenseNumber?: string | null;
  gstNumber?: string | null;
  drugLicenseNumber?: string | null;
  /** The FSSAI food licence, 14 digits. */
  fssaiNumber?: string | null;
  licenseExpiryDate?: string | null;
  verified?: boolean | null;
  featured?: boolean | null;
  status?: string | null;
}

/** com.salesmanager.shop.model.store.ReadableMerchantStoreList (GET /api/v1/nearbyStore, /api/v1/private/stores) */
export interface ReadableMerchantStoreList extends ReadableList {
  data?: ReadableMerchantStore[] | null;
}

/** java.time.LocalTime: Jackson writes [hour, minute(, second)] or "HH:mm:ss" depending on configuration. */
export type LocalTimeJson = string | number[] | null;

/** ReadableMerchantStoreDetails.SeoConfigDetails */
export interface SeoConfigDetails {
  metaTitle?: string | null;
  metaDescription?: string | null;
  metaKeywords?: string | null;
  ogTitle?: string | null;
  ogDescription?: string | null;
  ogImage?: string | null;
  canonicalUrl?: string | null;
  robotsIndex?: boolean;
  robotsFollow?: boolean;
  structuredData?: string | null;
}

/** ReadableMerchantStoreDetails.BusinessHoursDetails */
export interface BusinessHoursDetails {
  dayOfWeek?: number | null;
  openingTime?: LocalTimeJson;
  closingTime?: LocalTimeJson;
  closed?: boolean;
  twentyFourHours?: boolean;
}

/** ReadableMerchantStoreDetails.DeliveryConfigDetails */
export interface DeliveryConfigDetails {
  deliveryEnabled?: boolean;
  deliveryRadiusKm?: number | null;
  minimumOrderAmount?: number | null;
  deliveryCharge?: number | null;
  freeDeliveryAbove?: number | null;
  estimatedDeliveryMin?: number | null;
  estimatedDeliveryMax?: number | null;
  sameDayDelivery?: boolean;
  expressDelivery?: boolean;
  pickupEnabled?: boolean;
}

/** ReadableMerchantStoreDetails.DeliveryZoneDetails */
export interface DeliveryZoneDetails {
  zoneName?: string | null;
  postalCode?: string | null;
  deliveryCharge?: number | null;
  minimumOrderAmount?: number | null;
  freeDeliveryAbove?: number | null;
  estimatedDeliveryMin?: number | null;
  estimatedDeliveryMax?: number | null;
  active?: boolean;
}

/** ReadableMerchantStoreDetails.HomepageSectionDetails and PageSectionDetails */
export interface SectionDetails {
  sectionType?: string | null;
  title?: string | null;
  subtitle?: string | null;
  imageUrl?: string | null;
  content?: string | null;
  configuration?: string | null;
  displayOrder?: number | null;
  active?: boolean;
}

/** ReadableMerchantStoreDetails.NavigationDetails */
export interface NavigationDetails {
  label?: string | null;
  url?: string | null;
  icon?: string | null;
  displayOrder?: number | null;
  openNewTab?: boolean;
  active?: boolean;
  children?: NavigationDetails[] | null;
}

/** ReadableMerchantStoreDetails.PageDetails */
export interface PageDetails {
  pageType?: string | null;
  slug?: string | null;
  title?: string | null;
  description?: string | null;
  published?: boolean;
  metaTitle?: string | null;
  metaDescription?: string | null;
  version?: number | null;
  sections?: SectionDetails[] | null;
}

/** ReadableMerchantStoreDetails.PaymentConfigDetails: flags only, never settings or keys */
export interface PaymentConfigDetails {
  codEnabled?: boolean;
  onlinePaymentEnabled?: boolean;
  upiEnabled?: boolean;
  paymentProvider?: string | null;
  active?: boolean;
}

/** ReadableMerchantStoreDetails.PolicyDetails */
export interface PolicyDetails {
  policyType?: string | null;
  title?: string | null;
  content?: string | null;
  active?: boolean;
}

/** ReadableMerchantStoreDetails.SocialLinkDetails */
export interface SocialLinkDetails {
  platform?: string | null;
  url?: string | null;
  displayOrder?: number | null;
  active?: boolean;
}

/** ReadableMerchantStoreDetails.ThemeConfigDetails */
export interface ThemeConfigDetails {
  themeName?: string | null;
  primaryColor?: string | null;
  secondaryColor?: string | null;
  accentColor?: string | null;
  backgroundColor?: string | null;
  textColor?: string | null;
  fontFamily?: string | null;
  borderRadius?: string | null;
  buttonStyle?: string | null;
  cardStyle?: string | null;
  headerStyle?: string | null;
  footerStyle?: string | null;
  customCss?: string | null;
}

/** com.salesmanager.shop.model.store.ReadableMerchantStoreDetails (GET /api/v1/merchant/store/{code}/details) */
export interface ReadableMerchantStoreDetails extends ReadableMerchantStore {
  seoConfig?: SeoConfigDetails | null;
  businessHours?: BusinessHoursDetails[] | null;
  deliveryConfig?: DeliveryConfigDetails | null;
  deliveryZones?: DeliveryZoneDetails[] | null;
  homepageSections?: SectionDetails[] | null;
  navigations?: NavigationDetails[] | null;
  pages?: PageDetails[] | null;
  paymentConfig?: PaymentConfigDetails | null;
  policies?: PolicyDetails[] | null;
  socialLinks?: SocialLinkDetails[] | null;
  themeConfig?: ThemeConfigDetails | null;
  supportedLanguageCodes?: string[] | null;
  /** Below this quantity the storefront says "only a few left" (ADR 0022); null when the store set none. */
  lowStockThreshold?: number | null;
}

/** com.salesmanager.shop.model.order.total.ReadableOrderTotal (and OrderTotal) */
export interface ReadableOrderTotal {
  code?: string | null;
  title?: string | null;
  text?: string | null;
  module?: string | null;
  value?: number | null;
  total?: string | null;
}

/** com.salesmanager.shop.model.shoppingcart.ReadableShoppingCartItem */
export interface ReadableShoppingCartItem extends ReadableProduct {
  subTotal?: number | null;
  displaySubTotal?: string | null;
}

/** GET /api/v1/auth/customer/carts: one of the signed-in customer's open carts (ADR 0042). */
export interface ReadableAccountCart {
  code: string;
  storeCode: string;
  storeName?: string | null;
  storeSlug?: string | null;
  currency?: string | null;
  itemCount: number;
  updated?: string | null;
}

/** POST /api/v1/auth/cart/{code}/claim: the account's cart after a device cart was claimed. */
export interface ReadableClaimedCart {
  cart: ReadableShoppingCart | null;
  /** True when the device cart was merged into the account's open cart and removed. */
  merged: boolean;
  /** SKUs whose quantity was lowered to the stock on hand while merging. */
  reduced: string[];
}

/** com.salesmanager.shop.model.shoppingcart.ReadableShoppingCart */
export interface ReadableShoppingCart {
  id?: number | null;
  code?: string | null;
  subtotal?: number | null;
  displaySubTotal?: string | null;
  total?: number | null;
  displayTotal?: string | null;
  quantity?: number;
  order?: number | null;
  promoCode?: string | null;
  customer?: number | null;
  products?: ReadableShoppingCartItem[] | null;
  totals?: ReadableOrderTotal[] | null;
  /** What the cart's offer code gives now (storefront plan R3); null without a code or while offers are off. */
  offer?: ReadableCartOffer | null;
}

/** com.salesmanager.shop.model.storefront.offer.ReadableCartOffer */
export interface ReadableCartOffer {
  code?: string | null;
  title?: string | null;
  /** The saving while valid. */
  discount?: number | null;
  valid?: boolean;
  /** OFFER_ENDED, OFFER_MIN_ORDER, OFFER_SIGN_IN... when it gives nothing now. */
  errorCode?: string | null;
  message?: string | null;
  /** For OFFER_MIN_ORDER: what is still needed. */
  amountToUnlock?: number | null;
}

/** GET /api/v1/store/offers: a live offer of the store (no usage counts). */
export interface ReadablePublicOffer {
  code: string;
  title: string;
  terms?: string | null;
  kind: "PERCENT" | "FLAT";
  value: number;
  minOrder?: number | null;
  maxDiscount?: number | null;
  /** yyyy-MM-ddTHH:mm, India time. */
  endsAt?: string | null;
  categoryIds?: number[] | null;
  signInRequired?: boolean;
}

/** The offer an order used (order page and confirmation, storefront plan R3). */
export interface ReadableOrderOffer {
  code?: string | null;
  title?: string | null;
  discount?: number | null;
  /** USED, or RELEASED once the order was cancelled. */
  status?: string | null;
}

/** A pharmacy's rating (storefront plan §11.4): no average under 3 reviews; stars[0] is one star. */
export interface ReadableReviewSummary {
  average?: number | null;
  count: number;
  stars: number[];
}

/** GET /api/v1/store/reviews?store= */
export interface ReadableStoreReviewList {
  summary: ReadableReviewSummary;
  reviews: ReadablePublicReview[];
  recordsTotal: number;
  totalPages: number;
}

/** One product of a delivered order, as the order page offers it for review. */
export interface ReadableOrderProductReview {
  productId: number;
  sku?: string | null;
  name?: string | null;
  canReview: boolean;
  review?: ReadablePublicReview | null;
}

/** The review part of GET /api/v1/auth/orders/{id} (storefront plan §11.2). */
export interface ReadableOrderReview {
  canReview: boolean;
  existing?: ReadablePublicReview | null;
  editable?: boolean;
  products: ReadableOrderProductReview[];
}

/** A health article's reviewer as the public sees them: name and qualification only (storefront plan §9.4). */
export interface ReadableArticleReviewer {
  name: string;
  qualification: string;
}

/** One block of an article's body; text only, never markup (ADR 0047). */
export type ArticleBlock =
  | { type: "HEADING"; text: string; level?: number }
  | { type: "PARAGRAPH"; text: string }
  | { type: "LIST"; items: string[]; ordered?: boolean }
  | { type: "IMAGE"; src: string; alt: string }
  | { type: "CALLOUT"; text: string };

/** An article in a list (GET /api/v1/articles). */
export interface ReadableArticleCard {
  id: number;
  slug: string;
  title: string;
  summary: string;
  category: string;
  cover?: string | null;
  readingMinutes: number;
  reviewer?: ReadableArticleReviewer | null;
  publishedAt?: string | null;
  canonicalPath: string;
}

export interface ReadableArticleList {
  articles: ReadableArticleCard[];
  recordsTotal: number;
  totalPages: number;
}

/** A published article (GET /api/v1/articles/{slug}). */
export interface ReadableArticle extends Omit<ReadableArticleCard, "id"> {
  id: number;
  blocks: ArticleBlock[];
  author: string;
  reviewedAt?: string | null;
  metaTitle?: string | null;
  metaDescription?: string | null;
  related: ReadableArticleCard[];
}

/** GET /api/v1/storefront/features: features that wait for outside approval (ADR 0044). */
export interface StorefrontFeatures {
  offers: boolean;
  reviews: boolean;
  articles: boolean;
  analytics: boolean;
}

/** Cart item body (com.salesmanager.shop.model.shoppingcart.PersistableShoppingCartItem) */
export interface PersistableShoppingCartItem {
  /** Product SKU, never the database id. */
  product: string;
  quantity: number;
  attributes?: { id: number }[];
}

/** com.salesmanager.shop.model.order.ReadableOrderTotalSummary (GET /api/v1/cart/{code}/total) */
export interface ReadableOrderTotalSummary {
  subTotal?: string | null;
  total?: string | null;
  taxTotal?: string | null;
  totals?: ReadableOrderTotal[] | null;
}

/** com.salesmanager.shop.model.order.ReadableOrderProduct */
export interface ReadableOrderProduct {
  id?: number | null;
  productName?: string | null;
  price?: string | null;
  subTotal?: string | null;
  sku?: string | null;
  image?: string | null;
  orderedQuantity?: number;
  /** v1 orders carry the product itself; its name is in description.name. */
  product?: { sku?: string | null; description?: { name?: string | null } | null } | null;
  /** The line's share of the order's offer discount (storefront plan R3). */
  discount?: number | null;
  /** What one ordered unit is (units plan, phase 5), as the product is set up today. */
  soldAs?: ReadableSoldAs | null;
}

/** com.salesmanager.shop.model.order.total.ReadableTotal */
export interface ReadableTotal {
  totals?: ReadableOrderTotal[] | null;
  grandTotal?: string | null;
}

/** com.salesmanager.shop.model.order.v1.ReadableOrderConfirmation (POST .../cart/{code}/checkout) */
export interface ReadableOrderConfirmation {
  id?: number | null;
  billing?: Address | null;
  delivery?: Address | null;
  shipping?: string | null;
  payment?: string | null;
  total?: ReadableTotal | null;
  products?: ReadableOrderProduct[] | null;
  /** The offer the order used (storefront plan R3). */
  offer?: ReadableOrderOffer | null;
}

/** com.salesmanager.shop.model.order.v0.ReadableOrder (GET /api/v1/auth/orders[/{id}], /api/v1/auth/customer/orders) */
export interface ReadableOrder {
  id?: number | null;
  orderStatus?: string | null;
  /** java.util.Date: an epoch-millisecond number or an ISO string, depending on Jackson settings. */
  datePurchased?: string | number | null;
  currency?: string | null;
  paymentModule?: string | null;
  paymentType?: string | null;
  comments?: string | null;
  total?: ReadableOrderTotal | null;
  tax?: ReadableOrderTotal | null;
  shipping?: ReadableOrderTotal | null;
  totals?: ReadableOrderTotal[] | null;
  products?: ReadableOrderProduct[] | null;
  billing?: Address | null;
  delivery?: Address | null;
  store?: ReadableMerchantStore | null;
  customer?: ReadableCustomer | null;
  /** The steps the order reached, oldest first (ADR 0020). Staff notes are not included. */
  statusHistory?: ReadableOrderStep[] | null;
  /** The statuses the pharmacy may move the order to next; empty once it is finished. */
  nextStatuses?: string[] | null;
  /** Order attributes (OrderEntity.attributes); deliveryMethod is DELIVERY or PICKUP (ADR 0020). */
  attributes?: { key?: string | null; value?: string | null }[] | null;
  /** The GST invoice (order detail only): null when the store does not issue invoices online. */
  invoice?: ReadableOrderDocument | null;
  /** The credit note of an invoiced order that was cancelled; null when there is none. */
  creditNote?: ReadableOrderDocument | null;
  /** The offer the order used (storefront plan R3). */
  offer?: ReadableOrderOffer | null;
  /** What the customer can review for this order (storefront plan R4); absent while reviews are off. */
  review?: ReadableOrderReview | null;
}

/** com.salesmanager.shop.model.order.ReadableOrderDocument (customer frontend Phase 4, 4.2) */
export interface ReadableOrderDocument {
  available?: boolean | null;
  number?: string | null;
  /** ISO-8601 day, e.g. 2026-12-23. */
  date?: string | null;
}

/** com.salesmanager.shop.model.order.history.ReadableOrderStep */
/** GET /api/v1/cart/{code}/delivery: one way to get the order, priced for the cart (ADR 0020). */
export interface ReadableDeliveryOption {
  method: "DELIVERY" | "PICKUP" | string;
  available: boolean;
  /** Why it cannot be used, in words for the customer. */
  message?: string | null;
  charge: number;
  displayCharge?: string | null;
  free: boolean;
  minimumOrder?: number | null;
  freeDeliveryAbove?: number | null;
  displayFreeDeliveryAbove?: string | null;
  estimatedMinutesMin?: number | null;
  estimatedMinutesMax?: number | null;
  zoneName?: string | null;
}

/** With configured false the store has no delivery settings and checkout takes the cart total. */
export interface ReadableDeliveryOptions {
  configured: boolean;
  subTotal?: number | null;
  options: ReadableDeliveryOption[];
}

export interface ReadableOrderStep {
  status?: string | null;
  /** ISO-8601 instant in UTC, e.g. 2026-12-18T10:15:30Z; null when the time is unknown. */
  date?: string | null;
  /** True on the step of a cancellation the customer made themselves (customer frontend 4.3). */
  byCustomer?: boolean | null;
}

/** com.salesmanager.shop.model.order.v0.ReadableOrderList */
export interface ReadableOrderList extends ReadableList {
  orders?: ReadableOrder[] | null;
}

/** com.salesmanager.shop.model.order.transaction.ReadableTransaction (POST .../payment/init) */
export interface ReadableTransaction {
  id?: number | null;
  orderId?: number | null;
  details?: string | null;
  transactionDate?: string | null;
  amount?: string | null;
  paymentType?: string | null;
  transactionType?: string | null;
}

/** com.salesmanager.shop.model.order.shipping.ReadableShippingSummary (GET .../cart/{code}/shipping) */
export interface ReadableShippingSummary {
  shipping?: number | null;
  handling?: number | null;
  shippingModule?: string | null;
  shippingOption?: string | null;
  freeShipping?: boolean;
  taxOnShipping?: boolean;
  shippingQuote?: boolean;
  shippingText?: string | null;
  handlingText?: string | null;
}

/** com.salesmanager.shop.model.content.ContentDescription (name, title, description and friendly URL) */
export type ContentDescription = NamedEntityDescription;

/** com.salesmanager.shop.model.content.box.ReadableContentBox */
export interface ReadableContentBox {
  name?: string | null;
  contentType?: string | null;
  description?: ContentDescription | null;
}

/** com.salesmanager.shop.model.content.page.ReadableContentPage */
export interface ReadableContentPage extends ReadableContentBox {
  path?: string | null;
  linkToMenu?: boolean;
}

/** com.salesmanager.shop.model.system.Configs (GET /api/v1/config) */
export interface Configs {
  facebook?: string | null;
  pinterest?: string | null;
  ga?: string | null;
  instagram?: string | null;
  allowOnlinePurchase?: boolean;
  displaySearchBox?: boolean;
  displayContactUs?: boolean;
  displayShipping?: boolean;
  displayCustomerSection?: boolean;
  displayAddToCartOnFeaturedItems?: boolean;
  displayCustomerAgreement?: boolean;
  displayPagesMenu?: boolean;
}

/** com.salesmanager.shop.model.customer.shophistory.ShopInteractionRequest (ADR 0025) */
export interface ShopInteractionRequest {
  storeCode: string;
  interactionType: "PRODUCT_VIEW" | "ADD_TO_CART";
}

/** What a shop in the history can do now; a hidden shop is not returned at all. */
export type ShopStatus = "ACTIVE" | "NOT_ACCEPTING_ORDERS" | "UNAVAILABLE";

/** com.salesmanager.shop.model.customer.shophistory.ReadableShopHistory */
export interface ReadableShopHistory {
  storeId: number;
  storeName?: string | null;
  slug?: string | null;
  logo?: string | null;
  status: ShopStatus;
  /** ISO 8601. */
  lastInteractionAt: string;
}

/** com.salesmanager.shop.model.customer.shophistory.ReadableShopCard */
export interface ReadableShopCard {
  storeCode: string;
  storeId: number;
  storeName?: string | null;
  slug?: string | null;
  logo?: string | null;
  status: ShopStatus;
}

/** A saved address of the signed-in customer's address book (ADR 0041, Phase 3b). */
export type AddressLabel = 'HOME' | 'WORK' | 'OTHER';

export interface PersistableCustomerAddress {
  label: AddressLabel;
  /** Only with label OTHER; at most 40 characters. */
  customLabel?: string | null;
  firstName: string;
  lastName?: string | null;
  phone: string;
  addressLine: string;
  landmark?: string | null;
  city: string;
  stateProvince?: string | null;
  /** Two-letter country code. */
  country: string;
  postalCode: string;
  /** Read only when the address is created. */
  defaultAddress?: boolean;
}

export interface ReadableCustomerAddress extends PersistableCustomerAddress {
  id: number;
  defaultAddress: boolean;
  updatedAt?: string | null;
}

/** A product on one of the signed-in customer's saved lists (ADR 0042, Phase 2a). */
export type SavedListType = 'WISHLIST' | 'SAVED_FOR_LATER';

export interface ReadableSavedProduct {
  productId: number;
  sku?: string | null;
  list: SavedListType;
  quantity: number;
  savedAt?: string | null;
  storeCode: string;
  storeName?: string | null;
  storeSlug?: string | null;
  /** False when the pharmacy no longer offers it; `product` is then null. */
  available: boolean;
  name?: string | null;
  product?: ReadableProduct | null;
}

export interface SavedProductImportResult {
  added: number;
  alreadySaved: number;
  skipped: number;
}

/** GET /api/v1/auth/customer/order-events: one status change of one of the customer's orders (5.2). */
export interface ReadableOrderEvent {
  id: number;
  orderId: number;
  store?: { code?: string | null; name?: string | null; slug?: string | null } | null;
  status: string;
  /** ISO-8601 instant. */
  at: string;
}

export interface ReadableOrderEventList extends ReadableList {
  items?: ReadableOrderEvent[] | null;
}

/** GET /api/v1/auth/customer/preferences: promotional e-mail choices (5.4, D11). */
export interface ReadableCommunicationPreferences {
  consentTextVersion: string;
  consentText: string;
  /** True while the consent wording is a placeholder that has not been approved. */
  consentTextPlaceholder: boolean;
  preferences: {
    store: { code?: string | null; name?: string | null; slug?: string | null } | null;
    channel: string;
    category: string;
    optedIn: boolean;
    updatedAt?: string | null;
  }[];
}

export interface PersistableCommunicationPreferences {
  consentTextVersion: string;
  preferences: { store: string | null; channel: string; category: string; optedIn: boolean }[];
}
