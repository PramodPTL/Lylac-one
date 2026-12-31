// Stand-in backend for the journey tests (plan module 7.7).
//
// CI has no Lylac-One backend, so the journeys run against this small server instead. It answers
// the calls the storefront makes for browsing, search, the cart, checkout and sign-in, with two
// pharmacies, in the shapes of the backend's DTOs (src/types/api.ts names each Java class).
// It keeps carts and orders in memory, needs nothing beyond Node, and listens on the port the
// production build calls (NEXT_PUBLIC_API_URL, http://localhost:8080 in CI).
//
// It is test data, not a mock of every rule: journeys that need the real backend's behaviour
// (stock, tax, shipping) still need a test against the backend itself.
import { createServer } from "node:http";

const port = Number(process.env.STUB_API_PORT ?? 8080);

const CUSTOMER = { email: "asha@example.test", password: "Journey1pass" };
// A second account whose carts are kept per account, not per sign-in, so one test can sign in on
// two devices (two browser contexts) and see the same carts (ADR 0042). Only e2e/carts.spec.ts uses it.
const TRAVELLER = { email: "meera@example.test", password: "Journey1pass" };

const stores = {
  CITYCARE: {
    id: 11,
    code: "CITYCARE",
    name: "City Care Pharmacy",
    slug: "city-care",
    city: "Pune",
    methods: [{ code: "cod", paymentType: "COD", defaultSelected: true }],
    // Opening hours and licences for the store information page (customer frontend 6.7, 6.8):
    // 8 AM to 10 PM Monday to Saturday, closed on Sunday. Green Leaf has none.
    hours: [1, 2, 3, 4, 5, 6].map((day) => ({ dayOfWeek: day, openingTime: "08:00", closingTime: "22:00", closed: false, twentyFourHours: false }))
      .concat([{ dayOfWeek: 7, openingTime: null, closingTime: null, closed: true, twentyFourHours: false }]),
    licences: { pharmacyLicenseNumber: "MH-PUN-20B-1234", drugLicenseNumber: "DL-21-5678", gstNumber: "27ABCDE1234F1Z5", licenseExpiryDate: "2028-03-31" },
    // Delivery settings (ADR 0020): a flat charge, free from 500, pickup too. Green Leaf has none.
    delivery: { charge: 20, freeAbove: 500, etaMin: 30, etaMax: 60 },
    // Brands (manufacturers) and stock for the filters and quick add (customer frontend Phase 1).
    brands: [
      { id: 301, code: "acme", name: "Acme Pharma", about: "Acme Pharma makes everyday medicines in Pune." },
      { id: 302, code: "vitawell", name: "VitaWell" },
    ],
    products: [
      {
        id: 101,
        sku: "CC-PARA",
        name: "Paracetamol 500 mg tablets",
        slug: "paracetamol-500",
        price: 30,
        brand: 301,
        stock: 50,
        // Full product details for the product page (customer frontend 5.5 to 5.8).
        details: {
          description: "Relieves pain and fever.",
          highlights: "- Gentle on the stomach\n- Strip of 10 tablets",
          title: "Strip of 10 tablets",
          pharmacy: { prescriptionRequired: false, drugSchedule: "OTC", composition: "Paracetamol IP 500 mg" },
          productSpecifications: { length: 10, width: 5, height: 1, weight: 0.02, dimensionUnitOfMeasure: "cm", weightUnitOfMeasure: "kg" },
          properties: [{ code: "form", property: { name: "Form" }, propertyValue: { name: "Tablet" } }],
          images: ["para-front.png", "para-back.png"],
        },
      },
      { id: 102, sku: "CC-VITC", name: "Vitamin C 1000 mg tablets", slug: "vitamin-c-1000", price: 120, brand: 302, stock: 50, details: { pharmacy: { drugSchedule: "G" } } },
      { id: 103, sku: "CC-ZINC", name: "Zinc 50 mg tablets", slug: "zinc-50", price: 80, brand: 302, stock: 0 },
    ],
  },
  GREENLEAF: {
    id: 12,
    code: "GREENLEAF",
    name: "Green Leaf Chemists",
    slug: "green-leaf",
    city: "Mumbai",
    methods: [{ code: "payatpharmacy", paymentType: "COD", defaultSelected: true }],
    products: [
      { id: 201, sku: "GL-ORS", name: "ORS sachets, pack of 10", slug: "ors-sachets", price: 45 },
      { id: 202, sku: "GL-COUGH", name: "Cough syrup 100 ml", slug: "cough-syrup", price: 95 },
    ],
  },
};

// A store that arranged its home page in the new editor (storefront plan R1b). It is kept out of
// the store lists, so journeys that count stores are unchanged; only its own address finds it.
const section = (id, sectionType, displayOrder, settings, extra = {}) => ({
  id, sectionType, displayOrder, active: true, configuration: JSON.stringify({ v: 1, ...settings }), ...extra,
});
const arrangedStores = {
  SUNRISE: {
    id: 13,
    code: "SUNRISE",
    name: "Sunrise Medicals",
    slug: "sunrise",
    city: "Jodhpur",
    methods: [{ code: "cod", paymentType: "COD", defaultSelected: true }],
    products: [
      { id: 301, sku: "SR-ORS", name: "ORS sachets, pack of 10", slug: "sr-ors", price: 45, details: { pharmacy: { drugSchedule: "OTC" } } },
      { id: 302, sku: "SR-BALM", name: "Pain relief balm 25 g", slug: "sr-balm", price: 60, details: { pharmacy: { drugSchedule: "OTC" } } },
    ],
    sections: [
      section(1, "BANNER_CAROUSEL", 0, { slides: [
        { title: "Monsoon care", text: "Stay well this season." },
        { title: "Vitamins and supplements" },
        { title: "Baby care" },
      ] }),
      section(2, "A_TYPE_FROM_THE_FUTURE", 1, {}),
      section(3, "FAQ", 2, { items: [{ question: "Do you deliver?", answer: "Yes, within 5 km of the shop." }] }, { title: "Questions" }),
      section(4, "PRODUCT_ROW", 3, { source: "NEWEST", limit: 4 }, { title: "New arrivals" }),
      section(5, "CATEGORIES", 4, {}, { active: false }),
      section(6, "STORE_INFO", 5, { show: ["contact"] }),
      section(7, "SEARCH_TERMS", 6, { terms: ["Pain relief balm", "ORS"] }),
      // health articles (storefront plan R5): nothing while articles are off, as here
      section(8, "ARTICLES", 7, { articleIds: [501], limit: 3 }, { title: "Health reads" }),
    ],
  },
};

const money = (value) => `₹${value.toFixed(2)}`;

// The promotion guard (storefront plan §9.1): pharmacy details saved, no prescription, and no
// schedule or the OTC schedule.
const isPromotable = (product) => {
  const pharmacy = product.details?.pharmacy;
  if (!pharmacy || pharmacy.prescriptionRequired) return false;
  return !pharmacy.drugSchedule || pharmacy.drugSchedule.toUpperCase() === "OTC";
};

// The signed-in customer's order history (customer frontend Phase 4): 24 orders at two
// pharmacies, newest first, so the history has two pages of 20.
const ORDER_GROUPS = {
  active: ["ORDERED", "PROCESSED", "OUT_FOR_DELIVERY", "READY_FOR_PICKUP"],
  completed: ["DELIVERED"],
  cancelled: ["CANCELED", "REFUNDED"],
};
const customerOrders = Array.from({ length: 24 }, (_, index) => {
  const id = 4001 - index;
  const store = index % 3 === 2 ? stores.GREENLEAF : stores.CITYCARE;
  const status = index === 0 ? "OUT_FOR_DELIVERY" : index % 5 === 4 ? "CANCELED" : "DELIVERED";
  const product = store.products[0];
  return {
    id,
    orderStatus: status,
    datePurchased: new Date(Date.UTC(2026, 11, 18 - index, 4, 30)).toISOString(),
    currency: "INR",
    total: { value: product.price * 2 },
    products: [{ id: 1, sku: product.sku, productName: product.name, orderedQuantity: 2 }],
    store: { code: store.code, name: store.name },
  };
});

// Order updates (customer frontend 5.2): the latest status changes of the first three orders,
// newest first, as GET /api/v1/auth/customer/order-events derives them from the status history.
const orderEvents = customerOrders.slice(0, 3).flatMap((order, index) => [
  { id: 900 - index * 2, orderId: order.id, store: { code: order.store.code, name: order.store.name, slug: stores[order.store.code].slug }, status: order.orderStatus, at: new Date(Date.UTC(2026, 11, 23 - index, 6, 0)).toISOString() },
  { id: 899 - index * 2, orderId: order.id, store: { code: order.store.code, name: order.store.name, slug: stores[order.store.code].slug }, status: "ORDERED", at: new Date(Date.UTC(2026, 11, 22 - index, 6, 0)).toISOString() },
]);

// Promotional e-mail choices (5.4, D11), one set per sign-in like the address books. The wording is
// the backend's placeholder.
const CONSENT = { version: "placeholder-2026-12", text: "[Placeholder wording, not yet approved] Send me offers and news by e-mail from the senders I turn on below." };
const preferenceSets = new Map();

// Placed orders for the cancel journey (customer frontend 4.3), changed by POST .../cancel.
const placedOrders = new Map([
  [5001, { status: "ORDERED" }],
  [5002, { status: "ORDERED" }],
]);

// City Care links Vitamin C to its paracetamol; Sunrise sells its balm with its ORS.
const RELATIONS = {
  RELATED_ITEM: { 101: [102], 301: [302] },
  BUNDLED_ITEM: { 301: [302] },
};

// Reviews (storefront plan R4): City Care has three published pharmacy reviews; the customer's
// delivered orders can be reviewed. The storefront asks only while the features call says reviews
// are on, which the journeys set in the browser.
const STORE_REVIEWS = {
  CITYCARE: [
    { id: 11, rating: 5, text: "Medicines came within the hour.", month: "2026-12", firstName: "Meena", verified: true, edited: false, reply: "Thank you, Meena.", repliedAt: "2026-12-20" },
    { id: 12, rating: 4, text: "Helpful pharmacist on the phone.", month: "2026-12", firstName: "Ravi", verified: true, edited: false },
    { id: 13, rating: 3, text: null, month: "2026-11", firstName: "Asha", verified: true, edited: true },
  ],
};
// The customer's own reviews, one set per signed-in session (like the address books), so journeys
// running side by side, or a retry, never find another run's review on the same order.
const myStoreReviews = new Map();
const myProductReviews = new Map();
let nextReview = 100;

function reviewSummary(list) {
  const stars = [0, 0, 0, 0, 0];
  list.forEach((review) => { stars[review.rating - 1] += 1; });
  const total = list.reduce((sum, review) => sum + review.rating, 0);
  return { average: list.length >= 3 ? Math.round((total / list.length) * 10) / 10 : null, count: list.length, stars };
}

function storeReviewsOf(code) {
  // the published list is the fixed one, so a journey that writes a review changes no other journey's count
  return STORE_REVIEWS[code] || [];
}

/** The order page's review part for a delivered order: the pharmacy and its promotable products. */
function orderReview(order, session) {
  if (order.orderStatus !== "DELIVERED") return null;
  const store = stores[order.store.code];
  const existing = myStoreReviews.get(`${session}:${order.id}`)?.review ?? null;
  const products = order.products
    .map((line) => store.products.find((product) => product.sku === line.sku))
    .filter((product) => product && isPromotable(product))
    .map((product) => {
      const review = myProductReviews.get(`${session}:${order.id}:${product.id}`) ?? null;
      return { productId: product.id, sku: product.sku, name: product.name, canReview: !review, review };
    });
  return { canReview: !existing, existing, editable: true, products };
}

function reviewText(body) {
  const text = typeof body?.body === "string" ? body.body : typeof body?.description === "string" ? body.description : "";
  if (/(https?:\/\/|www\.)/i.test(text)) return { refusal: { errorCode: "REVIEW_TEXT_LINK", message: "A review cannot contain a web address." } };
  return { text: text.trim() || null };
}

function placedOrderDto(id, state) {
  const store = stores.CITYCARE;
  const product = store.products[0];
  const statusHistory = [{ status: "ORDERED", date: "2026-12-23T04:30:00Z" }];
  if (state.status === "CANCELED") statusHistory.push({ status: "CANCELED", date: state.cancelledAt, byCustomer: true });
  if (state.status === "PROCESSED") statusHistory.push({ status: "PROCESSED", date: "2026-12-23T04:40:00Z" });
  return {
    id,
    orderStatus: state.status,
    datePurchased: "2026-12-23T04:30:00.000+00:00",
    currency: "INR",
    totals: [{ code: "order.total.total", value: product.price }],
    products: [{ id: 1, sku: product.sku, productName: product.name, orderedQuantity: 1, price: money(product.price), subTotal: money(product.price) }],
    store: { code: store.code, name: store.name, phone: "+91 20 5550 1234", profile: { slug: store.slug, acceptingOrders: true } },
    statusHistory,
    nextStatuses: state.status === "ORDERED" ? ["PROCESSED", "CANCELED"] : state.status === "PROCESSED" ? ["OUT_FOR_DELIVERY", "READY_FOR_PICKUP", "CANCELED"] : [],
    invoice: { available: false },
    creditNote: null,
  };
}

// The invoice and credit note fields of an order's detail (customer frontend 4.2, N3).
function orderDocuments(order) {
  if (order.store.code !== "CITYCARE") return { invoice: null, creditNote: null };
  const number = `SI/2026-27/${String(order.id).padStart(5, "0")}`;
  const invoice = { available: true, number, date: order.datePurchased.slice(0, 10) };
  const creditNote = order.orderStatus === "CANCELED" ? { available: true, number: number.replace("SI/", "CN/"), date: invoice.date } : null;
  return { invoice, creditNote };
}

// GET /api/v1/auth/customer/orders with status (comma list) and pharmacy (store code) filters.
function listCustomerOrders(params) {
  const statusParam = params.get("status");
  const pharmacy = params.get("pharmacy");
  let orders = customerOrders;
  if (statusParam) {
    const wanted = statusParam.split(",").map((value) => value.trim().toUpperCase()).filter(Boolean);
    const known = Object.values(ORDER_GROUPS).flat();
    if (wanted.some((value) => !known.includes(value) && value !== "PREPARING")) {
      return { status: 400, body: { message: "Unknown order status" } };
    }
    orders = orders.filter((order) => wanted.includes(order.orderStatus));
  }
  if (pharmacy) orders = orders.filter((order) => order.store.code === pharmacy.toUpperCase());
  const count = Math.max(1, Math.min(Number(params.get("count") ?? 20) || 20, 100));
  const page = Math.max(0, Number(params.get("page") ?? 0) || 0);
  const slice = orders.slice(page * count, page * count + count);
  return {
    status: 200,
    body: { orders: slice, recordsTotal: orders.length, totalPages: Math.ceil(orders.length / count), number: page },
  };
}

// ReadableDirectoryStore
function listedStore(store) {
  return { code: store.code, name: store.name, slug: store.slug, city: store.city, address: "1 Market Road", acceptingOrders: true };
}

function storeDto(store) {
  return {
    id: store.id,
    code: store.code,
    name: store.name,
    email: `orders@${store.slug}.example.test`,
    phone: "+91 20 5555 0100",
    currency: "INR",
    defaultLanguage: "en",
    retailer: true,
    address: { address: "1 Market Road", city: store.city, country: "IN", postalCode: "411001" },
    profile: {
      slug: store.slug,
      shortDescription: `${store.name}, ${store.city}`,
      acceptingOrders: true,
      verified: true,
      status: "ACTIVE",
    },
  };
}

function brandOf(product) {
  for (const store of Object.values(stores)) {
    const brand = (store.brands || []).find((entry) => entry.id === product.brand);
    if (brand) return brand;
  }
  return null;
}

function productDto(product) {
  const stock = product.stock ?? 50;
  const brand = brandOf(product);
  return {
    id: product.id,
    sku: product.sku,
    description: { id: product.id, language: "en", name: product.name, friendlyUrl: product.slug },
    finalPrice: money(product.price),
    price: product.price,
    quantity: stock,
    available: true,
    visible: true,
    canBePurchased: stock > 0,
    ratingCount: 0,
    manufacturer: brand ? { id: brand.id, code: brand.code, description: { name: brand.name } } : null,
    ...productDetails(product),
  };
}

// The optional details a product carries in this stand-in, in the backend's shapes.
function productDetails(product) {
  const details = product.details;
  if (!details) return {};
  const images = (details.images || []).map((name, index) => ({
    id: index + 1,
    imageUrl: `http://localhost:${port}/static/products/${name}`,
    defaultImage: index === 0,
    order: index,
  }));
  return {
    description: {
      id: product.id,
      language: "en",
      name: product.name,
      friendlyUrl: product.slug,
      description: details.description ?? null,
      highlights: details.highlights ?? null,
      title: details.title ?? null,
    },
    pharmacy: details.pharmacy ? { productId: product.id, ...details.pharmacy } : undefined,
    productSpecifications: details.productSpecifications,
    properties: details.properties,
    image: images[0],
    images,
  };
}

// A 1 x 1 transparent PNG for the stand-in product pictures.
const PIXEL = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=", "base64");

// The product list's filters, sort and paging, as GET /api/v1/products applies them (ProductApi).
function listProducts(store, params) {
  const name = (params.get("name") ?? "").toLowerCase();
  const brand = params.get("manufacturer");
  const category = params.get("category");
  const min = params.has("minPrice") ? Number(params.get("minPrice")) : null;
  const max = params.has("maxPrice") ? Number(params.get("maxPrice")) : null;
  const sort = params.get("sort");
  if ((min !== null && (!Number.isFinite(min) || min < 0)) || (max !== null && (!Number.isFinite(max) || max < 0))) {
    return { status: 400, body: { message: "minPrice and maxPrice must be 0 or more" } };
  }
  if (min !== null && max !== null && min > max) return { status: 400, body: { message: "minPrice is above maxPrice" } };
  if (sort && !["price_asc", "price_desc", "newest"].includes(sort)) {
    return { status: 400, body: { message: "sort must be one of price_asc, price_desc, newest" } };
  }
  const sku = (params.get("sku") ?? "").toLowerCase();
  let products = (store ? store.products : []).filter((product) => product.name.toLowerCase().includes(name));
  // ProductApi matches sku as a part of the code, ignoring case.
  if (sku) products = products.filter((product) => product.sku.toLowerCase().includes(sku));
  if (brand) products = products.filter((product) => String(product.brand) === brand);
  if (category && store && category !== String(store.id * 10)) products = [];
  if (min !== null) products = products.filter((product) => product.price >= min);
  if (max !== null) products = products.filter((product) => product.price <= max);
  if (params.get("inStock") === "true") products = products.filter((product) => (product.stock ?? 50) > 0);
  // ProductApi's promotable=true keeps only products the promotion guard allows (storefront plan §9.1).
  if (params.get("promotable") === "true") products = products.filter(isPromotable);
  if (sort === "price_asc") products = [...products].sort((a, b) => a.price - b.price);
  if (sort === "price_desc") products = [...products].sort((a, b) => b.price - a.price);
  if (sort === "newest") products = [...products].sort((a, b) => b.id - a.id);
  const count = Math.max(1, Math.min(Number(params.get("count") ?? 100) || 100, 200));
  const page = Math.max(0, Number(params.get("page") ?? 0) || 0);
  const slice = products.slice(page * count, page * count + count);
  return {
    status: 200,
    body: { products: slice.map(productDto), recordsTotal: products.length, totalPages: Math.max(1, Math.ceil(products.length / count)), number: slice.length },
  };
}

const categoryDto = (store) => ({
  id: store.id * 10,
  code: `${store.code}-PAIN`,
  description: { name: "Pain relief", friendlyUrl: "pain-relief" },
  productCount: store.products.length,
  visible: true,
  children: [],
});

// Recently visited shops (ADR 0025): the card of a store, and the signed-in customer's history.
const shopCard = (store) => ({ storeId: store.id, storeName: store.name, slug: store.slug, logo: null, status: "ACTIVE" });
// Kept per sign-in, so journeys running side by side do not see each other's history.
const shopHistories = new Map();

const storeOf = (url) => { const code = url.searchParams.get("store") ?? ""; return stores[code] ?? arrangedStores[code] ?? null; };
const allProducts = () => [...Object.values(stores), ...Object.values(arrangedStores)].flatMap((store) => store.products.map((product) => ({ store, product })));

// Carts and orders live in memory for the life of the test run.
const carts = new Map();
let nextCart = 1;
let nextOrder = 5001;

// Store offers (storefront plan R3). The switch is off here, as on a real server until the
// owner turns it on; a journey that tests the offers answers the features call itself. The routes
// below answer either way: this server is test data, not every rule.
const OFFERS = {
  CITYCARE: [
    { code: "SAVE10", title: "10% off everyday care", terms: "One use per order.",
      kind: "PERCENT", value: 10, minOrder: 100, maxDiscount: 50, endsAt: "2099-12-31T23:59", categoryIds: [], signInRequired: false },
    { code: "FLAT30", title: "₹30 off", terms: null, kind: "FLAT", value: 30, minOrder: null, maxDiscount: null,
      endsAt: "2099-12-31T23:59", categoryIds: [], signInRequired: false },
  ],
};

// What a cart's code gives now, worked out as StoreOfferService does for the stand-in's carts.
function offerOf(cart) {
  if (!cart.promo) return null;
  const offer = (OFFERS[cart.store.code] ?? []).find((item) => item.code === cart.promo);
  if (!offer) return { offer: null, refusal: { errorCode: "OFFER_NOT_FOUND", message: "This code is not valid at this pharmacy." } };
  const goods = cart.lines.reduce((sum, { product, quantity }) => sum + product.price * quantity, 0);
  if (offer.minOrder && goods < offer.minOrder) {
    const more = Math.round((offer.minOrder - goods) * 100) / 100;
    return { offer, refusal: { errorCode: "OFFER_MIN_ORDER", message: `Add ₹${more} more to use this offer.`, amountToUnlock: more } };
  }
  const eligible = cart.lines.filter(({ product }) => isPromotable(product)).reduce((sum, { product, quantity }) => sum + product.price * quantity, 0);
  if (!eligible) return { offer, refusal: { errorCode: "OFFER_NO_ELIGIBLE_ITEMS", message: "No item in your cart can take this offer." } };
  let discount = offer.kind === "FLAT" ? Math.min(offer.value, eligible) : Math.round(eligible * offer.value) / 100;
  if (offer.maxDiscount) discount = Math.min(discount, offer.maxDiscount);
  return { offer, discount: Math.round(discount * 100) / 100 };
}

function promoRoute(method, cart, code) {
  if (method === "DELETE") {
    cart.promo = null;
    return { status: 200, body: cartDto(cart) };
  }
  const previous = cart.promo;
  cart.promo = String(code).trim().toUpperCase();
  const worked = offerOf(cart);
  if (worked.refusal) {
    cart.promo = previous;
    return { status: 400, body: worked.refusal };
  }
  return { status: 201, body: cartDto(cart) };
}

function cartDto(cart) {
  const products = cart.lines.map(({ product, quantity }) => ({
    ...productDto(product),
    quantity,
    subTotal: product.price * quantity,
    displaySubTotal: money(product.price * quantity),
  }));
  const goods = products.reduce((sum, line) => sum + line.subTotal, 0);
  const worked = offerOf(cart);
  const discount = worked && !worked.refusal ? worked.discount : 0;
  const subtotal = goods - discount;
  return {
    id: cart.id,
    code: cart.code,
    subtotal,
    displaySubTotal: money(subtotal),
    total: subtotal,
    displayTotal: money(subtotal),
    promoCode: cart.promo ?? null,
    offer: !worked
      ? null
      : worked.refusal
        ? { code: cart.promo, title: worked.offer?.title ?? null, discount: null, valid: false, ...worked.refusal }
        : { code: worked.offer.code, title: worked.offer.title, discount, valid: true },
    quantity: cart.lines.reduce((sum, line) => sum + line.quantity, 0),
    order: cart.order,
    products,
    totals: [
      { code: "order.total.subtotal", title: "order.total.subtotal", value: goods, text: money(goods) },
      ...(discount ? [{ code: "order.total.discount", title: "order.total.subtotal", value: discount, text: worked.offer.code }] : []),
      { code: "order.total.total", title: "order.total.total", value: subtotal, text: money(subtotal) },
    ],
  };
}

// GET /api/v1/cart/{code}/delivery: delivery and pickup priced for the cart (ADR 0020).
function deliveryOptions(cart) {
  const settings = cart.store.delivery;
  if (!settings) return { configured: false, options: [] };
  const subTotal = cartDto(cart).subtotal;
  const charge = subTotal >= settings.freeAbove ? 0 : settings.charge;
  return {
    configured: true,
    subTotal,
    options: [
      {
        method: "DELIVERY",
        available: true,
        charge,
        displayCharge: money(charge),
        free: charge === 0,
        freeDeliveryAbove: settings.freeAbove,
        displayFreeDeliveryAbove: money(settings.freeAbove),
        estimatedMinutesMin: settings.etaMin,
        estimatedMinutesMax: settings.etaMax,
      },
      { method: "PICKUP", available: true, charge: 0, displayCharge: money(0), free: true },
    ],
  };
}

// Sets a line to the quantity asked for, as the backend's PUT /cart/{code} does (module 5.1).
function setLine(cart, body) {
  const found = cart.store.products.find((product) => product.sku === body?.product);
  if (!found) return { status: 404, body: { message: `Product ${body?.product} is not sold by ${cart.store.name}` } };
  const quantity = Number(body.quantity ?? 1);
  cart.lines = cart.lines.filter((line) => line.product.sku !== found.sku);
  if (quantity > 0) cart.lines.push({ product: found, quantity });
  return null;
}

let nextSession = 1;

// A JWT-shaped token: the storefront reads its expiry and drops an expired one.
function token(email = CUSTOMER.email) {
  const part = (value) => Buffer.from(JSON.stringify(value)).toString("base64url");
  const exp = Math.floor(Date.now() / 1000) + 3600;
  return `${part({ alg: "none", typ: "JWT" })}.${part({ sub: email, exp, jti: nextSession++ })}.journey`;
}

/** Whose carts a signed-in call reaches: one sign-in for the main customer, the account for TRAVELLER. */
function cartOwnerOf(session) {
  try {
    const claims = JSON.parse(Buffer.from(String(session).replace(/^Bearer /, "").split(".")[1], "base64url").toString());
    return claims.sub === TRAVELLER.email ? `account:${TRAVELLER.email}` : `session:${session}`;
  } catch {
    return null;
  }
}

const openCart = (cart) => !cart.order;

// The signed-in cart routes (ADR 0042): a cart is reachable when it has no owner or is the caller's.
function accountCartRoute(method, url, path, body, owner) {
  let match;
  const mine = (cart) => cart && (!cart.owner || cart.owner === owner);
  if (method === "GET" && path === "/api/v1/auth/customer/carts") {
    const list = [...carts.values()]
      .filter((cart) => cart.owner === owner && openCart(cart))
      .map((cart) => ({
        code: cart.code,
        storeCode: cart.store.code,
        storeName: cart.store.name,
        storeSlug: cart.store.slug,
        currency: "INR",
        itemCount: cart.lines.reduce((sum, line) => sum + line.quantity, 0),
      }));
    return { status: 200, body: list };
  }
  if (method === "POST" && path === "/api/v1/auth/cart") {
    const store = storeOf(url);
    if (!store) return { status: 400, body: { message: "No store" } };
    const existing = [...carts.values()].find((cart) => cart.owner === owner && cart.store === store && openCart(cart));
    if (existing) {
      const line = existing.lines.find((item) => item.product.sku === body?.product);
      return setLine(existing, { ...body, quantity: Number(body?.quantity ?? 1) + (line?.quantity ?? 0) }) ?? { status: 201, body: cartDto(existing) };
    }
    const cart = { id: nextCart, code: `journey-cart-${nextCart}`, store, lines: [], order: null, owner };
    nextCart += 1;
    const problem = setLine(cart, body);
    if (problem) return problem;
    carts.set(cart.code, cart);
    return { status: 201, body: cartDto(cart) };
  }
  if ((match = path.match(/^\/api\/v1\/auth\/cart\/([^/]+)\/promo(\/([^/]+))?$/)) && (method === "POST" ? match[3] : method === "DELETE")) {
    const cart = carts.get(decodeURIComponent(match[1]));
    if (!cart || cart.owner !== owner || cart.order) return { status: 404, body: { message: "Cart not found" } };
    return promoRoute(method, cart, decodeURIComponent(match[3] ?? ""));
  }
  if (method === "POST" && (match = path.match(/^\/api\/v1\/auth\/cart\/([^/]+)\/claim$/))) {
    const device = carts.get(decodeURIComponent(match[1]));
    if (!device || !openCart(device) || !mine(device) || device.store !== storeOf(url)) {
      return { status: 404, body: { message: "Cart not found" } };
    }
    if (device.owner === owner) return { status: 200, body: { cart: cartDto(device), merged: false, reduced: [] } };
    const account = [...carts.values()].find((cart) => cart.owner === owner && cart.store === device.store && openCart(cart));
    if (!account) {
      device.owner = owner;
      return { status: 200, body: { cart: cartDto(device), merged: false, reduced: [] } };
    }
    const reduced = [];
    for (const { product, quantity } of device.lines) {
      const line = account.lines.find((item) => item.product.sku === product.sku);
      const wanted = (line?.quantity ?? 0) + quantity;
      const kept = product.stock == null ? wanted : Math.min(wanted, product.stock);
      if (kept < wanted) reduced.push(product.sku);
      setLine(account, { product: product.sku, quantity: kept });
    }
    carts.delete(device.code);
    return { status: 200, body: { cart: cartDto(account), merged: true, reduced } };
  }
  if ((match = path.match(/^\/api\/v1\/auth\/cart\/([^/]+)(\/delivery|\/product\/([^/]+))?$/))) {
    const cart = carts.get(decodeURIComponent(match[1]));
    if (!mine(cart) || cart.store !== storeOf(url)) return { status: 404, body: { message: "Cart not found" } };
    if (method === "GET" && match[2] === "/delivery") return { status: 200, body: deliveryOptions(cart) };
    if (method === "GET" && !match[2]) return { status: 200, body: cartDto(cart) };
    if (!openCart(cart)) return { status: 409, body: { message: "This cart has already been ordered" } };
    if (method === "PUT" && !match[2]) return setLine(cart, body) ?? { status: 201, body: cartDto(cart) };
    if (method === "DELETE" && match[3]) {
      cart.lines = cart.lines.filter((line) => line.product.sku !== decodeURIComponent(match[3]));
      return { status: 200, body: cart.lines.length ? cartDto(cart) : undefined };
    }
  }
  return null;
}

const profile = {
  id: 77,
  userName: CUSTOMER.email,
  emailAddress: CUSTOMER.email,
  firstName: "Asha",
  lastName: "Rao",
  language: "en",
  billing: { firstName: "Asha", lastName: "Rao", country: "IN" },
};

// Address books (ADR 0041), one per signed-in session so tests running side by side do not share
// one; the shared profile above is left alone.
const addressBooks = new Map();
let nextAddressId = 900;
const ADDRESS_LABELS = ["HOME", "WORK", "OTHER"];

function addressProblem(body) {
  if (!body || !ADDRESS_LABELS.includes(body.label)) return "The label must be HOME, WORK or OTHER";
  if (body.customLabel && body.label !== "OTHER") return "A custom name is only for the label OTHER";
  for (const field of ["firstName", "phone", "addressLine", "city", "country", "postalCode"]) {
    if (!String(body[field] ?? "").trim()) return `The ${field} is required`;
  }
  if (body.country === "IN" && !/^[1-9][0-9]{5}$/.test(body.postalCode)) return "The PIN code must be 6 digits";
  return null;
}

function addressRoute(method, path, body, session) {
  const book = addressBooks.get(session) ?? [];
  addressBooks.set(session, book);
  const sorted = () => [...book].sort((a, b) => Number(b.defaultAddress) - Number(a.defaultAddress) || b.updatedAt - a.updatedAt);
  const view = (a) => ({ ...a, updatedAt: new Date(a.updatedAt).toISOString() });
  const fields = (b) => ({
    label: b.label, customLabel: b.label === "OTHER" ? b.customLabel || null : null, firstName: b.firstName,
    lastName: b.lastName || null, phone: b.phone, addressLine: b.addressLine, landmark: b.landmark || null,
    city: b.city, stateProvince: b.stateProvince || null, country: b.country, postalCode: b.postalCode,
  });
  let match;
  if (path === "/api/v1/auth/customer/addresses") {
    if (method === "GET") return { status: 200, body: sorted().map(view) };
    if (method === "POST") {
      const problem = addressProblem(body);
      if (problem) return { status: 400, body: { message: problem } };
      if (book.length >= 10) return { status: 409, body: { message: "You can keep at most 10 addresses" } };
      const makeDefault = book.length === 0 || !!body.defaultAddress;
      if (makeDefault) book.forEach((a) => (a.defaultAddress = false));
      const created = { id: nextAddressId++, ...fields(body), defaultAddress: makeDefault, updatedAt: Date.now() };
      book.push(created);
      return { status: 201, body: view(created) };
    }
  }
  if ((match = path.match(/^\/api\/v1\/auth\/customer\/addresses\/(\d+)(\/default)?$/))) {
    const found = book.find((a) => String(a.id) === match[1]);
    if (!found) return { status: 404, body: { message: "Address not found" } };
    if (method === "PUT" && match[2]) {
      book.forEach((a) => (a.defaultAddress = a === found));
      found.updatedAt = Date.now();
      return { status: 204, body: null };
    }
    if (method === "PUT") {
      const problem = addressProblem(body);
      if (problem) return { status: 400, body: { message: problem } };
      Object.assign(found, fields(body), { updatedAt: Date.now() });
      return { status: 200, body: view(found) };
    }
    if (method === "DELETE") {
      book.splice(book.indexOf(found), 1);
      if (found.defaultAddress && book.length) sorted()[0].defaultAddress = true;
      return { status: 204, body: null };
    }
  }
  return null;
}

// Saved products (ADR 0042), one set of lists per signed-in session, like the address books.
const savedLists = new Map();

function savedRoute(method, url, path, body, session) {
  const lists = savedLists.get(session) ?? { WISHLIST: [], SAVED_FOR_LATER: [] };
  savedLists.set(session, lists);
  const productIn = (storeCode, id) => stores[String(storeCode || "").toUpperCase()]?.products.find((p) => String(p.id) === String(id));
  const save = (list, productId, storeCode, quantity) => {
    if (!lists[list]) return { status: 400, body: { message: "The list must be WISHLIST or SAVED_FOR_LATER" } };
    const product = productIn(storeCode, productId);
    if (!product) return { status: 404, body: { message: "Product not found" } };
    const existing = lists[list].find((row) => row.productId === product.id);
    if (existing) {
      if (list === "SAVED_FOR_LATER" && quantity) existing.quantity = quantity;
      return { status: 204, body: null };
    }
    if (lists[list].length >= 100) return { status: 409, body: { message: "A list can hold at most 100 products" } };
    lists[list].unshift({ productId: product.id, storeCode: String(storeCode).toUpperCase(), quantity: list === "SAVED_FOR_LATER" ? quantity || 1 : 1 });
    return { status: 201, body: null };
  };
  let match;
  if (method === "GET" && path === "/api/v1/auth/customer/saved-products") {
    const list = url.searchParams.get("list") || "WISHLIST";
    if (!lists[list]) return { status: 400, body: { message: "The list must be WISHLIST or SAVED_FOR_LATER" } };
    return {
      status: 200,
      body: lists[list].map((row) => {
        const store = stores[row.storeCode];
        const product = productIn(row.storeCode, row.productId);
        return { ...row, list, storeName: store.name, storeSlug: store.slug, available: true, name: product.name, sku: product.sku, product: productDto(product) };
      }),
    };
  }
  if (method === "POST" && path === "/api/v1/auth/customer/saved-products/import") {
    const result = { added: 0, alreadySaved: 0, skipped: 0 };
    for (const item of body?.items ?? []) {
      const answer = save(body.list, item.productId, item.storeCode, item.quantity);
      if (answer.status === 201) result.added += 1;
      else if (answer.status === 204) result.alreadySaved += 1;
      else result.skipped += 1;
    }
    return { status: 200, body: result };
  }
  if ((match = path.match(/^\/api\/v1\/auth\/customer\/saved-products\/([A-Z_]+)\/(\d+)$/))) {
    if (method === "PUT") return save(match[1], match[2], url.searchParams.get("store"), Number(url.searchParams.get("quantity")) || undefined);
    if (method === "DELETE") {
      if (!lists[match[1]]) return { status: 400, body: { message: "The list must be WISHLIST or SAVED_FOR_LATER" } };
      lists[match[1]] = lists[match[1]].filter((row) => String(row.productId) !== match[2]);
      return { status: 204, body: null };
    }
  }
  return null;
}

// Saved pharmacies (FavouriteStoreApi), one list for each sign-in.
const favouriteStores = new Map();
function favouriteRoute(method, path, session) {
  const codes = favouriteStores.get(session) ?? [];
  if (method === "GET") return { status: 200, body: codes.map((code) => listedStore(stores[code])) };
  const code = decodeURIComponent(path.split("/").pop()).toUpperCase();
  if (method === "PUT") {
    if (!stores[code]) return { status: 404, body: { message: "Pharmacy not found" } };
    if (codes.includes(code)) return { status: 204, body: null };
    favouriteStores.set(session, [code, ...codes]);
    return { status: 201, body: null };
  }
  if (method !== "DELETE") return null;
  favouriteStores.set(session, codes.filter((saved) => saved !== code));
  return { status: 204, body: null };
}

async function readBody(request) {
  let raw = "";
  for await (const chunk of request) raw += chunk;
  if (!raw) return null;
  try {
    return JSON.parse(raw);
  } catch {
    return null;
  }
}

function route(method, url, body, authed, session) {
  const path = url.pathname;
  let match;
  if (path === "/__health") return { status: 200, body: { ok: true } };

  if (method === "GET" && path === "/api/v1/shop-history/stores") {
    const codes = (url.searchParams.get("codes") ?? "").toUpperCase().split(",");
    const cards = codes.filter((code) => stores[code]).map((code) => ({ storeCode: code, ...shopCard(stores[code]) }));
    return { status: 200, body: cards };
  }

  // Stores
  if (method === "GET" && (match = path.match(/^\/api\/v1\/store\/slug\/([^/]+)$/))) {
    const store = [...Object.values(stores), ...Object.values(arrangedStores)].find((item) => item.slug === decodeURIComponent(match[1]));
    return store ? { status: 200, body: storeDto(store) } : { status: 404, body: { message: "Store not found" } };
  }
  if (method === "GET" && (match = path.match(/^\/api\/v1\/merchant\/store\/([^/]+)\/details$/))) {
    const store = stores[decodeURIComponent(match[1])] ?? arrangedStores[decodeURIComponent(match[1])];
    if (!store) return { status: 404, body: { message: "Store not found" } };
    return {
      status: 200,
      body: {
        ...storeDto(store),
        ...(store.licences ? { profile: { ...storeDto(store).profile, ...store.licences } } : {}),
        businessHours: store.hours ?? [],
        // The store's delivery settings, as the details call returns them (free delivery hint, §8.7).
        ...(store.delivery
          ? { deliveryConfig: { deliveryEnabled: true, deliveryCharge: store.delivery.charge, freeDeliveryAbove: store.delivery.freeAbove } }
          : {}),
        homepageSections: store.sections ?? [],
        navigations: [],
        pages: [],
        policies: [],
        socialLinks: [],
      },
    };
  }
  // Lylac-One's lists across pharmacies (StoreDirectoryApi): only City Care agreed to be listed, and
  // only products known to need no prescription are in them.
  if (method === "GET" && path === "/api/v1/directory/products") {
    const q = (url.searchParams.get("q") || "").toLowerCase();
    const listed = stores.CITYCARE.products.filter((product) => isPromotable(product) && product.name.toLowerCase().includes(q));
    const page = Number(url.searchParams.get("page")) || 0;
    return {
      status: 200,
      body: {
        products: page > 0 ? [] : listed.map((product) => ({ store: listedStore(stores.CITYCARE), product: productDto(product) })),
        recordsTotal: listed.length,
        totalPages: listed.length ? 1 : 0,
      },
    };
  }
  if (method === "GET" && path === "/api/v1/directory/stores") {
    const matches = ["", stores.CITYCARE.city.toLowerCase()].includes((url.searchParams.get("city") || "").toLowerCase())
      && stores.CITYCARE.name.toLowerCase().includes((url.searchParams.get("q") || "").toLowerCase());
    return { status: 200, body: { stores: matches ? [listedStore(stores.CITYCARE)] : [], recordsTotal: matches ? 1 : 0, totalPages: matches ? 1 : 0 } };
  }
  if (method === "GET" && path === "/api/v1/directory/cities") {
    return { status: 200, body: [{ name: stores.CITYCARE.city, pharmacies: 1 }] };
  }
  if (method === "GET" && path === "/api/v1/nearbyStore") {
    return { status: 200, body: { data: Object.values(stores).map(storeDto), recordsTotal: 2, totalPages: 1 } };
  }

  // Catalogue
  if (method === "GET" && path === "/api/v1/products") return listProducts(storeOf(url), url.searchParams);
  if (method === "GET" && (match = path.match(/^\/api\/v1\/product\/(friendly\/)?([^/]+)$/))) {
    const key = decodeURIComponent(match[2]);
    const store = storeOf(url);
    const found = allProducts().find(
      ({ store: owner, product }) =>
        (!store || owner === store) && (match[1] ? product.slug === key : String(product.id) === key),
    );
    return found ? { status: 200, body: productDto(found.product) } : { status: 404, body: { message: "Product not found" } };
  }
  // Public reviews carry safe fields only (storefront plan R0): City Care's paracetamol has one.
  if (method === "GET" && /^\/api\/v1\/product\/101\/reviews$/.test(path) && storeOf(url)?.code === "CITYCARE") {
    return { status: 200, body: [{ id: 1, rating: 4, text: "Worked well for my fever.", month: "2026-11", firstName: "Asha", verified: true, edited: false }] };
  }
  // Related and bought-together products (ProductRelationshipApi, storefront plan §8.8). Links are
  // the store's own; BUNDLED_ITEM keeps promotable products only, as the backend does.
  if (method === "GET" && (match = path.match(/^\/api\/v1\/product\/([^/]+)\/related$/))) {
    const store = storeOf(url);
    const type = url.searchParams.get("type") || "RELATED_ITEM";
    if (!["RELATED_ITEM", "BUNDLED_ITEM"].includes(type)) return { status: 400, body: { message: "Unknown relation type" } };
    const links = (RELATIONS[type] || {})[match[1]] || [];
    let found = (store?.products || []).filter((product) => links.includes(product.id));
    if (type === "BUNDLED_ITEM") found = found.filter(isPromotable);
    return { status: 200, body: found.map(productDto) };
  }
  if (method === "GET" && /^\/api\/v1\/product\/[^/]+\/reviews$/.test(path)) return { status: 200, body: [] };
  // One category of the store (CategoryApi); another store's answers 404.
  if (method === "GET" && (match = path.match(/^\/api\/v1\/category\/id\/(\d+)$/))) {
    const store = storeOf(url);
    if (!store || match[1] !== String(store.id * 10)) return { status: 404, body: { message: "Category not found" } };
    return { status: 200, body: categoryDto(store) };
  }
  // Best sellers (StorefrontCatalogApi, storefront plan §7.3): count 1 to 12, promotable products only.
  if (method === "GET" && path === "/api/v1/products/best-sellers") {
    const count = Number(url.searchParams.get("count") ?? 10);
    if (!Number.isInteger(count) || count < 1 || count > 12) return { status: 400, body: { message: "count must be from 1 to 12" } };
    const sellers = (storeOf(url)?.products || []).filter(isPromotable).slice(0, count);
    return { status: 200, body: { products: sellers.map(productDto), recordsTotal: sellers.length, totalPages: 1, number: sellers.length } };
  }
  if (method === "GET" && path === "/api/v1/category") {
    const store = storeOf(url);
    return { status: 200, body: { categories: store ? [categoryDto(store)] : [], recordsTotal: store ? 1 : 0 } };
  }
  // The featured group (ProductGroupApi): City Care features its Vitamin C and its paracetamol.
  // With promotable=true only products saved as not needing a prescription, with no schedule or
  // OTC, stay (the promotion guard, storefront plan §9.1): the paracetamol.
  if (method === "GET" && path === "/api/v1/products/group/FEATURED_ITEM") {
    let featured = (storeOf(url)?.products || []).filter((product) => ["CC-VITC", "CC-PARA"].includes(product.sku));
    if (url.searchParams.get("promotable") === "true") featured = featured.filter(isPromotable);
    return { status: 200, body: { products: featured.map(productDto), recordsTotal: featured.length, totalPages: 1 } };
  }
  // One manufacturer at the store (customer frontend 5.7); another store's answers 404.
  if (method === "GET" && (match = path.match(/^\/api\/v1\/manufacturer\/(\d+)$/))) {
    const brand = (storeOf(url)?.brands || []).find((item) => String(item.id) === match[1]);
    if (!brand) return { status: 404, body: { message: "Manufacturer not found" } };
    return { status: 200, body: { id: brand.id, code: brand.code, description: { name: brand.name, description: brand.about ?? null } } };
  }
  if (method === "GET" && path === "/api/v1/manufacturers") {
    const brands = storeOf(url)?.brands || [];
    return {
      status: 200,
      body: {
        manufacturers: brands.map((brand) => ({ id: brand.id, code: brand.code, description: { name: brand.name } })),
        recordsTotal: brands.length,
        totalPages: 1,
      },
    };
  }
  if (method === "POST" && path === "/api/v1/search") {
    const store = storeOf(url);
    const query = String(body?.query ?? "").toLowerCase();
    const products = (store ? store.products : []).filter((product) => product.name.toLowerCase().includes(query));
    return { status: 200, body: { products: products.map(productDto), count: products.length } };
  }
  // Names of the store's products that contain the query (the backend answers up to 15).
  if (method === "POST" && path === "/api/v1/search/autocomplete") {
    const store = storeOf(url);
    const query = String(body?.query ?? "").trim().toLowerCase();
    if (!store) return { status: 404, body: { message: "Store not found" } };
    if (!query) return { status: 400, body: { message: "query must not be empty" } };
    const values = store.products.filter((product) => product.name.toLowerCase().includes(query)).map((product) => product.name);
    return { status: 200, body: { values: values.slice(0, 15) } };
  }

  // Cart (ReadableShoppingCart). A cart belongs to the store in ?store=.
  if (method === "POST" && path === "/api/v1/cart") {
    const store = storeOf(url);
    if (!store) return { status: 400, body: { message: "No store" } };
    const cart = { id: nextCart, code: `journey-cart-${nextCart}`, store, lines: [], order: null };
    nextCart += 1;
    const problem = setLine(cart, body);
    if (problem) return problem;
    carts.set(cart.code, cart);
    return { status: 201, body: cartDto(cart) };
  }
  // A cart with an owner is reached only through /api/v1/auth/cart (ADR 0042).
  if (method === "GET" && (match = path.match(/^\/api\/v1\/cart\/([^/]+)\/delivery$/))) {
    const cart = carts.get(decodeURIComponent(match[1]));
    return cart && !cart.owner ? { status: 200, body: deliveryOptions(cart) } : { status: 404, body: { message: "Cart not found" } };
  }
  // Store offers and the features switch (storefront plan R3, ADR 0044).
  // A pharmacy asks for a demo (brand site plan 3.4), refused like PharmacyLeadService when the phone is wrong.
  if (method === "POST" && path === "/api/v1/leads") {
    return /^(\+?91|0)?[1-9]\d{9}$/.test(String(body?.phone ?? "").replace(/[\s-]/g, ""))
      ? { status: 201, body: { received: true } }
      : { status: 400, body: { errorCode: "LEAD_PHONE", message: "Enter a 10-digit phone number." } };
  }
  // Support tickets (brand site plan 4.1): one answered ticket, and the refusals of SupportTicketService.
  if (method === "POST" && path === "/api/v1/support/tickets") {
    return String(body?.message ?? "").trim() === ""
      ? { status: 400, body: { errorCode: "TICKET_MESSAGE", message: "Write what happened." } }
      : { status: 201, body: { number: "LY-7KQ4M2XB" } };
  }
  if (method === "POST" && path === "/api/v1/support/tickets/lookup") {
    const phone = String(body?.phone ?? "").replace(/\D/g, "").slice(-10);
    return body?.number === "LY-7KQ4M2XB" && phone === "9000000001"
      ? { status: 200, body: { number: "LY-7KQ4M2XB", topic: "RETURN", status: "WAITING", createdAt: "2026-12-30T10:00:00Z", updatedAt: "2026-12-31T10:00:00Z", replies: [{ message: "Please send us the batch number.", createdAt: "2026-12-31T10:00:00Z" }] } }
      : { status: 404, body: { errorCode: "TICKET_NOT_FOUND", message: "No ticket has this number and phone number." } };
  }
  if (method === "GET" && path === "/api/v1/storefront/features") {
    return { status: 200, body: { offers: false, reviews: false, articles: false, analytics: false } };
  }
  if (method === "GET" && path === "/api/v1/store/reviews") {
    const store = storeOf(url);
    if (!store) return { status: 404, body: { message: "Store not found" } };
    const list = storeReviewsOf(store.code);
    const count = Math.min(50, Math.max(1, Number(url.searchParams.get("count") ?? 10)));
    return { status: 200, body: { summary: reviewSummary(list), reviews: list.slice(0, count), recordsTotal: list.length, totalPages: Math.ceil(list.length / count) } };
  }
  if (method === "GET" && path === "/api/v1/store/offers") {
    const store = storeOf(url);
    return store ? { status: 200, body: OFFERS[store.code] ?? [] } : { status: 404, body: { message: "Store not found" } };
  }
  if ((match = path.match(/^\/api\/v1\/cart\/([^/]+)\/promo(\/([^/]+))?$/)) && (method === "POST" ? match[3] : method === "DELETE")) {
    const cart = carts.get(decodeURIComponent(match[1]));
    if (!cart || cart.owner || cart.order) return { status: 404, body: { message: "Cart not found" } };
    return promoRoute(method, cart, decodeURIComponent(match[3] ?? ""));
  }
  if ((match = path.match(/^\/api\/v1\/cart\/([^/]+)(\/product\/([^/]+))?$/))) {
    const cart = carts.get(decodeURIComponent(match[1]));
    if (!cart || cart.owner) return { status: 404, body: { message: "Cart not found" } };
    if (method === "GET" && !match[2]) return { status: 200, body: cartDto(cart) };
    if (method === "PUT" && !match[2]) return setLine(cart, body) ?? { status: 200, body: cartDto(cart) };
    if (method === "DELETE" && match[3]) {
      cart.lines = cart.lines.filter((line) => line.product.sku !== decodeURIComponent(match[3]));
      // As the backend: 204 with no body unless ?body=true asks for the remaining cart.
      if (url.searchParams.get("body") !== "true") return { status: 204, body: undefined };
      return { status: 200, body: cart.lines.length ? cartDto(cart) : undefined };
    }
  }

  // Checkout with an offline payment (ADR 0008), as a guest or signed in.
  if (method === "GET" && path === "/api/v1/payment/methods") {
    const store = storeOf(url);
    return { status: 200, body: store ? store.methods : [] };
  }
  if (method === "POST" && (match = path.match(/^\/api\/v1\/(auth\/)?cart\/([^/]+)\/checkout$/))) {
    if (match[1] && !authed) return { status: 401, body: { message: "Unauthorized" } };
    const cart = carts.get(decodeURIComponent(match[2]));
    const reachable = cart && (!cart.owner || (match[1] && cart.owner === cartOwnerOf(session)));
    if (!reachable || !cart.lines.length) return { status: 404, body: { message: "Cart not found" } };
    const offered = cart.store.methods.map((item) => item.code);
    if (!offered.includes(body?.payment?.paymentModule)) {
      return { status: 400, body: { message: "This pharmacy does not take that payment method" } };
    }
    // The amount must be the cart total plus the chosen method's charge, as the backend checks.
    const priced = deliveryOptions(cart);
    let total = cartDto(cart).total;
    if (priced.configured) {
      const chosen = priced.options.find((option) => option.method === (body?.deliveryMethod || "DELIVERY"));
      if (!chosen) return { status: 400, body: { message: "Choose delivery or pickup." } };
      total += chosen.charge;
    }
    // A saved address chosen at checkout must be the customer's own (ADR 0041).
    if (body?.deliveryAddressId != null) {
      const book = addressBooks.get(session) ?? [];
      if (!match[1] || !book.some((a) => a.id === body.deliveryAddressId)) {
        return { status: 404, body: { message: "Delivery address not found" } };
      }
    }
    if (Number(body?.payment?.amount) !== total) {
      return { status: 400, body: { message: `Payment.amount does not match what the system has calculated ${total}` } };
    }
    cart.order = nextOrder;
    nextOrder += 1;
    return {
      status: 201,
      body: {
        id: cart.order,
        payment: body.payment.paymentModule,
        total: { grandTotal: money(total), totals: [] },
        offer: (() => {
          const worked = offerOf(cart);
          return worked && !worked.refusal ? { code: worked.offer.code, title: worked.offer.title, discount: worked.discount, status: "USED" } : null;
        })(),
        products: cart.lines.map(({ product, quantity }) => ({ sku: product.sku, productName: product.name, orderedQuantity: quantity })),
      },
    };
  }

  // Sign-in (AuthenticationResponse) and the signed-in customer's profile.
  if (method === "POST" && path === "/api/v1/customer/login") {
    if (body?.username === CUSTOMER.email && body?.password === CUSTOMER.password) {
      return { status: 200, body: { id: profile.id, token: token() } };
    }
    if (body?.username === TRAVELLER.email && body?.password === TRAVELLER.password) {
      return { status: 200, body: { id: 78, token: token(TRAVELLER.email) } };
    }
    return { status: 401, body: { message: "Bad credentials" } };
  }
  if (path.startsWith("/api/v1/auth/")) {
    if (!authed) return { status: 401, body: { message: "Unauthorized" } };
    const cartAnswer = accountCartRoute(method, url, path, body, cartOwnerOf(session));
    if (cartAnswer) return cartAnswer;
    if (!shopHistories.has(session)) shopHistories.set(session, new Map());
    const shopHistory = shopHistories.get(session);
    if (method === "POST" && path === "/api/v1/auth/customer/shop-history/interactions") {
      const store = stores[String(body?.storeCode).toUpperCase()];
      if (!store) return { status: 404, body: { message: "Store not found" } };
      shopHistory.set(store.code, new Date().toISOString());
      return { status: 204, body: undefined };
    }
    if (method === "GET" && path === "/api/v1/auth/customer/shop-history") {
      const page = Number(url.searchParams.get("page") ?? 0);
      const count = Number(url.searchParams.get("count") ?? 5);
      const all = [...shopHistory].sort((a, b) => b[1].localeCompare(a[1]));
      const items = all
        .slice(page * count, (page + 1) * count)
        .map(([code, lastInteractionAt]) => ({ ...shopCard(stores[code]), lastInteractionAt }));
      return {
        status: 200,
        body: { items, number: items.length, totalPages: Math.ceil(all.length / count), recordsTotal: all.length },
      };
    }
    if (method === "GET" && path === "/api/v1/auth/customer/profile") return { status: 200, body: profile };
    // Buy again (customer frontend 6.5): at City Care the customer ordered Paracetamol most, then Vitamin C.
    if (method === "GET" && path === "/api/v1/auth/customer/frequent-products") {
      const store = storeOf(url);
      if (!store) return { status: 400, body: { message: "No store" } };
      const count = Number(url.searchParams.get("count") ?? 8);
      if (!(count >= 1 && count <= 20)) return { status: 400, body: { message: "count must be between 1 and 20" } };
      const ordered = store.code === "CITYCARE" ? [[store.products[0], 3], [store.products[1], 1]] : [];
      return { status: 200, body: ordered.slice(0, count).map(([product, times]) => ({ product: productDto(product), timesOrdered: times, lastOrdered: "2026-12-18" })) };
    }
    if (method === "GET" && path === "/api/v1/auth/customer/order-events") {
      const page = Number(url.searchParams.get("page") ?? 0);
      const count = Number(url.searchParams.get("count") ?? 20);
      if (!(count >= 1 && count <= 100)) return { status: 400, body: { message: "count must be between 1 and 100" } };
      const items = orderEvents.slice(page * count, (page + 1) * count);
      return { status: 200, body: { items, number: items.length, recordsTotal: orderEvents.length, totalPages: Math.ceil(orderEvents.length / count) } };
    }
    if (path === "/api/v1/auth/customer/preferences") {
      const senders = [null, stores.CITYCARE];
      const saved = preferenceSets.get(session) ?? new Map();
      const view = () => ({
        consentTextVersion: CONSENT.version,
        consentText: CONSENT.text,
        consentTextPlaceholder: true,
        preferences: senders.map((store) => ({
          store: store ? { code: store.code, name: store.name, slug: store.slug } : null,
          channel: "EMAIL",
          category: "PROMOTIONS",
          optedIn: saved.get(store ? store.code : "") ?? false,
          updatedAt: saved.has(store ? store.code : "") ? new Date().toISOString() : null,
        })),
      });
      if (method === "GET") return { status: 200, body: view() };
      if (method === "PUT") {
        if (body?.consentTextVersion !== CONSENT.version) return { status: 400, body: { message: "The consent wording has changed; please review it again" } };
        const next = new Map();
        for (const choice of body?.preferences ?? []) {
          if (choice.store && choice.store !== stores.CITYCARE.code) return { status: 400, body: { message: "You can only choose for pharmacies you have used" } };
          next.set(choice.store || "", Boolean(choice.optedIn));
        }
        preferenceSets.set(session, next);
        return { status: 200, body: view() };
      }
    }
    if (method === "GET" && path === "/api/v1/auth/customer/orders") return listCustomerOrders(url.searchParams);
    // Tax documents (customer frontend 4.2, N3): City Care is on the ERP and issues invoices once an
    // order leaves the shop; Green Leaf is not and issues none. A cancelled City Care order that was
    // invoiced also has a credit note. The PDF is a tiny stand-in file.
    const docMatch = method === "GET" && path.match(/^\/api\/v1\/auth\/orders\/(\d+)\/(invoice|credit-note)$/);
    if (docMatch) {
      const order = customerOrders.find((entry) => String(entry.id) === docMatch[1]);
      const docs = order ? orderDocuments(order) : {};
      const doc = docMatch[2] === "invoice" ? docs.invoice : docs.creditNote;
      if (!order || order.store.code !== String(url.searchParams.get("store")).toUpperCase() || !doc?.available) {
        return { status: 404, body: { message: "Not found" } };
      }
      return { status: 200, pdf: true, body: `%PDF-1.4 stand-in ${doc.number}` };
    }
    // Customer cancel (customer frontend 4.3): order 5001 is placed and can be cancelled; order 5002
    // looks placed, but the pharmacy starts preparing it first, so a cancel is refused with 409.
    const placedMatch = path.match(/^\/api\/v1\/auth\/orders\/(500[12])(\/cancel)?$/);
    if (placedMatch) {
      const id = Number(placedMatch[1]);
      const state = placedOrders.get(id);
      if (String(url.searchParams.get("store")).toUpperCase() !== "CITYCARE") return { status: 404, body: { message: "Not found" } };
      if (method === "POST" && placedMatch[2]) {
        if (id === 5002) {
          state.status = "PROCESSED";
          return { status: 409, body: { message: "Order 5002 is PROCESSED and can no longer be cancelled by the customer" } };
        }
        if (state.status !== "ORDERED") return { status: 409, body: { message: "Order is CANCELED" } };
        if (body?.reason && !["ORDERED_BY_MISTAKE", "CHANGED_MIND", "DELIVERY_TOO_SLOW", "FOUND_ELSEWHERE", "OTHER"].includes(body.reason)) {
          return { status: 400, body: { message: "Unknown cancel reason" } };
        }
        state.status = "CANCELED";
        state.cancelledAt = new Date().toISOString();
      }
      if (method === "GET" || method === "POST") return { status: 200, body: placedOrderDto(id, state) };
    }
    // Every order of the history has a detail; 4001 below has more.
    // Reviews of a delivered order (storefront plan R4)
    const reviewMatch = path.match(/^\/api\/v1\/auth\/orders\/(\d+)\/review$/);
    if (reviewMatch) {
      const order = customerOrders.find((entry) => String(entry.id) === reviewMatch[1]);
      if (!order || order.store.code !== String(url.searchParams.get("store")).toUpperCase()) return { status: 404, body: { errorCode: "ORDER_NOT_FOUND", message: "Order not found." } };
      if (order.orderStatus !== "DELIVERED") return { status: 409, body: { errorCode: "REVIEW_NOT_DELIVERED", message: "Not delivered." } };
      if (method === "DELETE") {
        myStoreReviews.delete(`${session}:${order.id}`);
        return { status: 204, body: null };
      }
      const checked = reviewText(body);
      if (checked.refusal) return { status: 400, body: checked.refusal };
      const had = myStoreReviews.get(`${session}:${order.id}`);
      if (method === "POST" && had) return { status: 409, body: { errorCode: "REVIEW_EXISTS", message: "Already reviewed." } };
      const review = { id: had?.review.id ?? nextReview++, rating: Number(body?.rating), text: checked.text, month: "2026-12", firstName: "Asha", verified: true, edited: method === "PUT" };
      myStoreReviews.set(`${session}:${order.id}`, { store: order.store.code, review });
      return { status: method === "POST" ? 201 : 200, body: review };
    }
    const productReviewMatch = path.match(/^\/api\/v1\/auth\/products\/(\d+)\/reviews(\/(\d+))?$/);
    if (productReviewMatch && (method === "POST" || method === "PUT" || method === "DELETE")) {
      const productId = Number(productReviewMatch[1]);
      const key = [...myProductReviews.keys()].find((k) => k.startsWith(`${session}:`) && k.endsWith(`:${productId}`));
      if (method === "DELETE") {
        if (key) myProductReviews.delete(key);
        return { status: 200, body: null };
      }
      const checked = reviewText(body);
      if (checked.refusal) return { status: 400, body: checked.refusal };
      const orderId = method === "PUT" && key ? Number(key.split(":").at(-2)) : Number(body?.orderId);
      const review = { id: myProductReviews.get(`${session}:${orderId}:${productId}`)?.id ?? nextReview++, rating: Number(body?.rating), text: checked.text, month: "2026-12", firstName: "Asha", verified: true, edited: method === "PUT" };
      myProductReviews.set(`${session}:${orderId}:${productId}`, review);
      return { status: method === "POST" ? 201 : 200, body: review };
    }
    if (method === "POST" && /^\/api\/v1\/auth\/reviews\/(store|product)\/\d+\/report$/.test(path)) {
      return { status: 202, body: null };
    }
    const detailMatch = method === "GET" && path.match(/^\/api\/v1\/auth\/orders\/(\d+)$/);
    if (detailMatch && detailMatch[1] !== "4001") {
      const order = customerOrders.find((entry) => String(entry.id) === detailMatch[1]);
      if (!order || order.store.code !== String(url.searchParams.get("store")).toUpperCase()) {
        return { status: 404, body: { message: "Not found" } };
      }
      return { status: 200, body: { ...order, totals: [{ code: "order.total.total", value: order.total.value }], ...orderDocuments(order), review: orderReview(order, session) } };
    }
    // One placed order that is out for delivery (ADR 0020), for the order page journey.
    if (method === "GET" && path === "/api/v1/auth/orders/4001") {
      const store = stores.CITYCARE;
      return {
        status: 200,
        body: {
          id: 4001,
          orderStatus: "OUT_FOR_DELIVERY",
          datePurchased: "2026-12-18T04:30:00.000+00:00",
          currency: "INR",
          paymentModule: "cod",
          paymentType: "COD",
          totals: [
            { code: "order.total.subtotal", value: 130 },
            { code: "order.total.total", value: 130 },
          ],
          // Paracetamol cost less then (the reorder check shows the new price); Zinc is now out of stock.
          products: [
            { id: 1, sku: "CC-PARA", productName: "Paracetamol 500 mg tablets", orderedQuantity: 2, price: "₹25.00", subTotal: "₹50.00" },
            { id: 2, sku: "CC-ZINC", productName: "Zinc 50 mg tablets", orderedQuantity: 1, price: "₹80.00", subTotal: "₹80.00" },
          ],
          attributes: [{ key: "deliveryMethod", value: "DELIVERY" }],
          delivery: { firstName: "Asha", lastName: "Rao", address: "12 MG Road", city: "Pune", postalCode: "411001" },
          store: { code: store.code, name: store.name, phone: "+91 20 5550 1234", profile: { slug: store.slug, acceptingOrders: true, whatsappNumber: "+91 98220 01234" } },
          statusHistory: [
            { status: "ORDERED", date: "2026-12-18T04:30:00Z" },
            { status: "PROCESSED", date: "2026-12-18T05:00:00Z" },
            { status: "OUT_FOR_DELIVERY", date: "2026-12-18T09:15:00Z" },
          ],
          nextStatuses: ["PROCESSED", "DELIVERED", "CANCELED"],
          ...orderDocuments(customerOrders[0]),
        },
      };
    }
    if (path.startsWith("/api/v1/auth/customer/saved-products")) {
      const answer = savedRoute(method, url, path, body, session);
      if (answer) return answer;
    }
    if (path.startsWith("/api/v1/auth/customer/favourite-stores")) {
      const answer = favouriteRoute(method, path, session);
      if (answer) return answer;
    }
    if (path.startsWith("/api/v1/auth/customer/addresses")) {
      const answer = addressRoute(method, path, body, session);
      if (answer) return answer;
    }
    if (method === "PATCH" && path === "/api/v1/auth/customer/address") {
      // Kept like the backend keeps it, so a reload shows the saved address.
      if (body?.billing) profile.billing = { ...profile.billing, ...body.billing };
      if (body?.delivery) profile.delivery = { ...(profile.delivery || {}), ...body.delivery };
      return { status: 200, body: {} };
    }
  }

  return { status: 404, body: { message: `The journey test server has no ${method} ${path}` } };
}

createServer(async (request, response) => {
  const url = new URL(request.url ?? "/", `http://localhost:${port}`);
  // The browser calls this server from the storefront's origin.
  response.setHeader("Access-Control-Allow-Origin", request.headers.origin ?? "*");
  response.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type, Accept");
  response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
  if (request.method === "OPTIONS") {
    response.writeHead(204).end();
    return;
  }
  if (request.method === "GET" && url.pathname.startsWith("/static/products/")) {
    response.writeHead(200, { "Content-Type": "image/png", "Cache-Control": "no-store" }).end(PIXEL);
    return;
  }
  const body = await readBody(request);
  const authed = /^Bearer .+\.journey$/.test(request.headers.authorization ?? "");
  const answer = route(request.method ?? "GET", url, body, authed, request.headers.authorization);
  if (answer.pdf) {
    response.setHeader("Access-Control-Expose-Headers", "Content-Disposition");
    response.writeHead(answer.status, {
      "Content-Type": "application/pdf",
      "Content-Disposition": "attachment",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
    });
    response.end(answer.body);
    return;
  }
  response.writeHead(answer.status, { "Content-Type": "application/json" });
  response.end(JSON.stringify(answer.body));
}).listen(port, () => {
  console.log(`Journey test API listening on http://localhost:${port}`);
});
