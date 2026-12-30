// Creates one demo pharmacy (GreenLeaf Pharmacy) through the public and admin APIs of a
// LOCAL Lylac-One backend: categories, products with pictures, staff users, customers and
// a few orders. All names, brands and licence numbers are invented.
//
//   node Lylac-one-api/tools/demo-seed/seed.mjs
//
// Needs the API on localhost (profile postgres,dev) and the storefront's node_modules
// (for `sharp`, which renders the pictures). It stops if the store already has a catalogue;
// an existing store with no categories is filled.
import { createRequire } from "node:module";

const require = createRequire(new URL("../../../Lylac-One_Frontend/package.json", import.meta.url));
const sharp = require("sharp");

const API = process.env.API_URL || "http://localhost:8080";
if (!/^http:\/\/(localhost|127\.0\.0\.1):/.test(API)) throw new Error("Demo data is for a local API only");

const STORE = "GREENLEAF";
const PASSWORD = "Test@1234";

async function call(method, path, { body, token, form } = {}) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body) headers["Content-Type"] = "application/json";
  const res = await fetch(API + path, { method, headers, body: form ?? (body && JSON.stringify(body)) });
  const text = await res.text();
  if (!res.ok) throw new Error(`${method} ${path} -> ${res.status} ${text.slice(0, 400)}`);
  try { return JSON.parse(text); } catch { return text; }
}

// ---------------------------------------------------------------- pictures
const esc = (s) => s.replace(/&/g, "&amp;").replace(/</g, "&lt;");

function wrap(text, max) {
  const lines = [""];
  for (const word of text.split(" ")) {
    const last = lines[lines.length - 1];
    if (last && (last + " " + word).length > max) lines.push(word);
    else lines[lines.length - 1] = last ? `${last} ${word}` : word;
  }
  return lines.slice(0, 3);
}

const lines = (list, x, y, size, color, weight = 700) =>
  list.map((l, i) => `<text x="${x}" y="${y + i * (size + 8)}" font-family="Arial" font-size="${size}" font-weight="${weight}" fill="${color}" text-anchor="middle">${esc(l)}</text>`).join("");

function packShape(form, color) {
  switch (form) {
    case "bottle":
      return `<rect x="335" y="95" width="130" height="80" rx="12" fill="#334155"/><rect x="250" y="165" width="300" height="520" rx="60" fill="${color}"/><rect x="268" y="290" width="264" height="290" rx="10" fill="#fff"/>`;
    case "tube":
      return `<path d="M270 130h260l-35 500H305z" fill="${color}"/><rect x="270" y="105" width="260" height="30" fill="#94a3b8"/><rect x="330" y="630" width="140" height="70" rx="10" fill="#334155"/><rect x="292" y="260" width="216" height="290" rx="10" fill="#fff"/>`;
    case "jar":
      return `<rect x="255" y="140" width="290" height="80" rx="14" fill="#334155"/><rect x="215" y="215" width="370" height="465" rx="40" fill="${color}"/><rect x="235" y="300" width="330" height="290" rx="10" fill="#fff"/>`;
    default:
      return `<polygon points="185,180 225,140 655,140 615,180" fill="${color}" opacity="0.6"/><polygon points="615,180 655,140 655,620 615,660" fill="${color}" opacity="0.8"/><rect x="185" y="180" width="430" height="480" fill="${color}"/><rect x="205" y="290" width="390" height="280" rx="10" fill="#fff"/>`;
  }
}

async function productPicture({ brand, name, pack, form, color, maker }) {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="800" height="800">
    <rect width="800" height="800" fill="#f8fafc"/><ellipse cx="400" cy="720" rx="250" ry="22" fill="#e2e8f0"/>
    ${packShape(form, color)}
    ${lines(wrap(brand, 13), 400, 345, 36, color)}
    ${lines(wrap(name, 24), 400, 445, 21, "#0f172a", 400)}
    ${lines([pack], 400, 525, 22, "#475569")}
    ${lines([maker], 400, 557, 16, "#64748b", 400)}
    ${lines(["DEMO PRODUCT"], 400, 770, 18, "#94a3b8")}
  </svg>`;
  return sharp(Buffer.from(svg)).png().toBuffer();
}

async function banner() {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="1600" height="500">
    <rect width="1600" height="500" fill="#047857"/><circle cx="1330" cy="250" r="210" fill="#10b981"/>
    <path d="M1280 130h100v70h70v100h-70v70h-100v-70h-70V200h70z" fill="#fff"/>
    <text x="100" y="230" font-family="Arial" font-size="84" font-weight="700" fill="#fff">GreenLeaf Pharmacy</text>
    <text x="100" y="310" font-family="Arial" font-size="36" fill="#d1fae5">Your neighbourhood pharmacy in Baner, Pune</text>
  </svg>`;
  return sharp(Buffer.from(svg)).png().toBuffer();
}

async function logo() {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="300" height="300">
    <rect width="300" height="300" rx="60" fill="#047857"/>
    <path d="M115 55h70v60h60v70h-60v60h-70v-60H55v-70h60z" fill="#fff"/>
  </svg>`;
  return sharp(Buffer.from(svg)).png().toBuffer();
}

function filePart(buffer, name, field = "file") {
  const form = new FormData();
  form.append(field, new Blob([buffer], { type: "image/png" }), name);
  return form;
}

// ---------------------------------------------------------------- data
const MAKERS = { AUR: "Aurora Labs", BLU: "Bluepeak Pharma", CED: "Cedarwell Health", DEW: "Dewdrop Care", ELM: "Elmfield Remedies" };

// [category code, name, color, products]
// product: [brand, generic name, pack, form, maker, price, discounted price | null, stock]
const CATALOGUE = [
  ["pain-relief", "Pain Relief", "#dc2626", [
    ["Dolvera 500", "Paracetamol 500 mg tablets", "15 tablets", "box", "AUR", 32, null, 250],
    ["Dolvera 650", "Paracetamol 650 mg tablets", "15 tablets", "box", "AUR", 38, 34, 200],
    ["Ibunexa 400", "Ibuprofen 400 mg tablets", "10 tablets", "box", "BLU", 28, null, 150],
    ["Flexora Gel", "Diclofenac pain relief gel", "30 g", "tube", "CED", 95, 82, 80],
    ["Sprainaway", "Pain relief spray", "55 g", "bottle", "ELM", 165, null, 45]]],
  ["cold-cough", "Cold and Cough", "#2563eb", [
    ["Coflin", "Cough relief syrup", "100 ml", "bottle", "BLU", 110, 99, 90],
    ["Nasoclear", "Saline nasal spray", "20 ml", "bottle", "DEW", 85, null, 60],
    ["Soothra", "Throat lozenges", "24 lozenges", "box", "ELM", 60, null, 120],
    ["Vapora Rub", "Vapour rub", "50 g", "jar", "ELM", 125, null, 75]]],
  ["digestive", "Digestive Health", "#ca8a04", [
    ["Acidex", "Antacid oral suspension", "170 ml", "bottle", "AUR", 135, 120, 70],
    ["Panzo 40", "Pantoprazole 40 mg tablets", "15 tablets", "box", "BLU", 145, null, 100],
    ["Rehydra", "Oral rehydration salts", "5 sachets", "box", "DEW", 105, null, 200],
    ["Isabella Husk", "Isabgol fibre powder", "100 g", "jar", "CED", 180, 160, 40]]],
  ["vitamins", "Vitamins and Supplements", "#ea580c", [
    ["Vitaday", "Daily multivitamin tablets", "30 tablets", "jar", "CED", 320, 279, 85],
    ["Ceevit 500", "Vitamin C chewable tablets", "20 tablets", "box", "AUR", 75, null, 150],
    ["Sunbone D3", "Vitamin D3 60000 IU capsules", "4 capsules", "box", "BLU", 130, null, 95],
    ["Calcora", "Calcium and Vitamin D3 tablets", "15 tablets", "box", "BLU", 115, null, 110],
    ["Omegrow", "Fish oil omega-3 capsules", "60 capsules", "jar", "CED", 650, 549, 30]]],
  ["diabetes", "Diabetes Care", "#0891b2", [
    ["Glucoview Meter", "Blood glucose meter kit", "1 kit", "box", "ELM", 1199, 999, 20],
    ["Glucoview Strips", "Blood glucose test strips", "50 strips", "box", "ELM", 850, null, 55],
    ["Sugarfree Drops", "Zero calorie sweetener", "25 ml", "bottle", "DEW", 140, null, 65],
    ["Metora 500", "Metformin 500 mg tablets", "20 tablets", "box", "AUR", 42, null, 180]]],
  ["heart-bp", "Heart and Blood Pressure", "#be123c", [
    ["BP Sense", "Digital blood pressure monitor", "1 unit", "box", "ELM", 2200, 1899, 12],
    ["Amlora 5", "Amlodipine 5 mg tablets", "15 tablets", "box", "BLU", 48, null, 140],
    ["Telmira 40", "Telmisartan 40 mg tablets", "15 tablets", "box", "AUR", 92, null, 130]]],
  ["skin-care", "Skin Care", "#db2777", [
    ["Dermasoft", "Moisturising lotion", "200 ml", "bottle", "DEW", 285, 249, 50],
    ["Sunshield 50", "Sunscreen gel SPF 50", "50 g", "tube", "DEW", 399, null, 45],
    ["Clotriva", "Clotrimazole antifungal cream", "30 g", "tube", "BLU", 78, null, 85],
    ["Aloe Pure", "Aloe vera gel", "150 g", "tube", "CED", 160, null, 60]]],
  ["hair-care", "Hair Care", "#7c3aed", [
    ["Danclear", "Anti-dandruff shampoo", "100 ml", "bottle", "DEW", 240, null, 55],
    ["Roothold Oil", "Hair oil with amla and bhringraj", "200 ml", "bottle", "CED", 190, 170, 40]]],
  ["oral-care", "Oral Care", "#0d9488", [
    ["Brightsmile", "Fluoride toothpaste", "150 g", "tube", "DEW", 99, null, 160],
    ["Gumguard", "Antiseptic mouthwash", "250 ml", "bottle", "DEW", 175, 149, 70],
    ["Softbrush Duo", "Soft bristle toothbrush", "Pack of 2", "box", "ELM", 90, null, 100]]],
  ["eye-ear", "Eye and Ear Care", "#4f46e5", [
    ["Lubritear", "Lubricating eye drops", "10 ml", "bottle", "AUR", 155, null, 60],
    ["Waxolve", "Ear wax softening drops", "10 ml", "bottle", "BLU", 88, null, 35],
    ["Lens Calm", "Contact lens solution", "120 ml", "bottle", "ELM", 220, null, 0]]],
  ["first-aid", "First Aid", "#b91c1c", [
    ["Quickstrip", "Adhesive bandage strips", "100 strips", "box", "ELM", 150, 130, 90],
    ["Povishield", "Povidone iodine solution", "100 ml", "bottle", "AUR", 96, null, 70],
    ["Cottonly", "Absorbent cotton roll", "100 g", "box", "ELM", 70, null, 120],
    ["Crepe Wrap", "Crepe bandage 8 cm", "1 roll", "box", "ELM", 185, null, 3]]],
  ["baby-care", "Baby Care", "#0284c7", [
    ["Tinytots Wipes", "Gentle baby wipes", "72 wipes", "box", "DEW", 149, 129, 100],
    ["Tinytots Rash Cream", "Nappy rash cream", "50 g", "tube", "DEW", 135, null, 45],
    ["Tinytots Diapers M", "Baby diaper pants, medium", "30 pants", "box", "DEW", 449, 399, 35]]],
  ["women-care", "Women's Care", "#a21caf", [
    ["Comfort Pads XL", "Sanitary pads, extra large", "30 pads", "box", "DEW", 299, 269, 80],
    ["Ferrofem", "Iron and folic acid tablets", "30 tablets", "box", "CED", 145, null, 90],
    ["Surecheck", "Pregnancy test kit", "1 kit", "box", "BLU", 60, null, 75]]],
  ["elderly-care", "Elderly Care", "#475569", [
    ["Ease Diapers L", "Adult diapers, large", "10 pieces", "box", "CED", 520, 475, 25],
    ["Steadystep", "Adjustable walking stick", "1 unit", "box", "ELM", 650, null, 8],
    ["Kneewell", "Knee support, medium", "1 pair", "box", "ELM", 480, null, 18]]],
  ["ayurveda", "Ayurveda and Herbal", "#15803d", [
    ["Chyawan Gold", "Chyawanprash", "500 g", "jar", "CED", 335, 299, 40],
    ["Ashwa Vital", "Ashwagandha tablets", "60 tablets", "jar", "CED", 225, null, 50],
    ["Tulsi Drops", "Tulsi herbal drops", "30 ml", "bottle", "CED", 120, null, 65]]],
  ["devices", "Health Devices", "#1e293b", [
    ["Thermoscan", "Digital thermometer", "1 unit", "box", "ELM", 225, 199, 40],
    ["Oxisense", "Fingertip pulse oximeter", "1 unit", "box", "ELM", 1299, 999, 15],
    ["Steam Mate", "Steam vaporiser", "1 unit", "box", "ELM", 349, null, 22],
    ["Scaleright", "Digital weighing scale", "1 unit", "box", "ELM", 1150, null, 0]]],
];

const STAFF = [
  ["owner@greenleaf.example.com", "Anita", "Kulkarni", "ADMIN", "Store admin (everything in this store)"],
  ["catalogue@greenleaf.example.com", "Rahul", "Deshpande", "ADMIN_CATALOGUE", "Products and categories"],
  ["orders@greenleaf.example.com", "Sneha", "Pawar", "ADMIN_ORDER", "Orders"],
];

const CUSTOMERS = [
  ["priya@example.com", "Priya", "Sharma", "9000000001", "12 Lake View Society, Baner", "411045"],
  ["arjun@example.com", "Arjun", "Mehta", "9000000002", "7 Hill Road, Aundh", "411007"],
  ["fatima@example.com", "Fatima", "Shaikh", "9000000003", "3 Rose Apartments, Pashan", "411021"],
  ["john@example.com", "John", "Dsouza", "9000000004", "45 Station Road, Balewadi", "411045"],
  ["meera@example.com", "Meera", "Iyer", "9000000005", "9 Garden Lane, Wakad", "411057"],
];

// ---------------------------------------------------------------- seed
const slugify = (s) => s.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
const text = (name, description) => ({ language: "en", name, title: name, description, friendlyUrl: slugify(name) });

// A database made before the rebrand has the super admin admin@shopizer.com; a new one has admin@lylac-one.com.
const adminLogin = async (username) => {
  try { return await call("POST", "/api/v1/private/login", { body: { username, password: "password" } }); }
  catch { return null; }
};
const { token } = (await adminLogin(process.env.LYLAC_ADMIN_EMAIL || "admin@lylac-one.com"))
  ?? (await adminLogin("admin@shopizer.com"));
const admin = { token };
const q = `?store=${STORE}`;

const stores = await call("GET", "/api/v1/private/stores?count=200", admin);
const exists = stores.data.some((s) => s.code === STORE);
if (exists && (await call("GET", `/api/v1/category${q}`)).categories.length) throw new Error(`Store ${STORE} already has a catalogue; nothing was changed`);

console.log("Store");
const day = (dayOfWeek, openingTime, closingTime) => ({ dayOfWeek, openingTime, closingTime, closed: false, twentyFourHours: false });
if (!exists) await call("POST", "/api/v1/private/store", {
  ...admin,
  body: {
    code: STORE, slug: "greenleaf-pharmacy", name: "GreenLeaf Pharmacy",
    email: "hello@greenleaf.example.com", phone: "9000000000",
    currency: "INR", defaultLanguage: "en", supportedLanguages: ["en"], inBusinessSince: "2018-04-01",
    weight: "KG", dimension: "CM",
    address: { address: "Shop 4, Sunrise Plaza, Baner Road", city: "Pune", stateProvince: "Maharashtra", country: "IN", postalCode: "411045" },
    profile: {
      shortDescription: "Medicines and wellness products, delivered across Baner and nearby.",
      description: "GreenLeaf is a demo neighbourhood pharmacy used for testing Lylac-One. All products and licence numbers are invented.",
      coverImageUrl: `${API}/static/files/${STORE}/IMAGE/greenleaf-cover.png`,
      acceptingOrders: true, supportEmail: "support@greenleaf.example.com", whatsappNumber: "9000000000",
      pharmacyLicenseNumber: "DEMO-PHARM-0001", drugLicenseNumber: "DEMO-DRUG-0001",
    },
    deliveryConfig: { deliveryEnabled: true, pickupEnabled: true, deliveryCharge: 40, freeDeliveryAbove: 499, minimumOrderAmount: 99, estimatedDeliveryMin: 30, estimatedDeliveryMax: 90, deliveryRadiusKm: 5, sameDayDelivery: true },
    paymentConfig: { codEnabled: true, onlinePaymentEnabled: false, upiEnabled: false, active: true },
    themeConfig: { primaryColor: "#047857", secondaryColor: "#10b981", accentColor: "#f59e0b" },
    businessHours: [1, 2, 3, 4, 5, 6].map((d) => day(d, "09:00", "22:00")).concat(day(7, "10:00", "14:00")),
    policies: [
      { policyType: "RETURN", title: "Returns", content: "Unopened products can be returned within 7 days. Medicines that need cold storage cannot be returned.", active: true },
      { policyType: "SHIPPING", title: "Delivery", content: "Delivery costs ₹40 and is free from ₹499. Orders usually arrive within 90 minutes.", active: true },
    ],
  },
});

await call("POST", `/api/v1/private/store/${STORE}/marketing/logo`, { ...admin, form: filePart(await logo(), "greenleaf-logo.png") });
const cover = filePart(await banner(), "greenleaf-cover.png", "qqfile");
cover.append("qquuid", "greenleaf-cover");
cover.append("qqfilename", "greenleaf-cover.png");
await call("POST", `/api/v1/private/content/images/add${q}`, { ...admin, form: cover });

for (const code of ["cod", "payatpharmacy"]) {
  await call("POST", `/api/v1/private/modules/payment${q}`, { ...admin, body: { code, active: true, defaultSelected: code === "cod", integrationKeys: {}, integrationOptions: {} } });
}

console.log("Manufacturers");
for (const [order, [code, name]] of Object.entries(MAKERS).entries()) {
  await call("POST", `/api/v1/private/manufacturer${q}`, { ...admin, body: { code, order, descriptions: [text(name, name)] } });
}

console.log("Categories and products");
let n = 0;
for (const [sortOrder, [code, categoryName, color, products]] of CATALOGUE.entries()) {
  await call("POST", `/api/v1/private/category${q}`, {
    ...admin,
    body: { code, sortOrder, visible: true, featured: sortOrder < 6, descriptions: [text(categoryName, `${categoryName} at GreenLeaf Pharmacy`)] },
  });
  for (const [position, [brand, generic, pack, form, maker, price, offer, stock]] of products.entries()) {
    const sku = `GL-${String(++n).padStart(3, "0")}`;
    const { id } = await call("POST", `/api/v2/private/product${q}`, {
      ...admin,
      body: {
        sku, identifier: sku, visible: true, canBePurchased: true, shipeable: true, sortOrder: position,
        price, quantity: stock, manufacturer: maker, categories: [{ code }],
        descriptions: [text(brand, `${generic}. ${pack}, by ${MAKERS[maker]}. Demo product: read the label and follow your doctor's or pharmacist's advice.`)],
      },
    });
    // A new product allows 1 unit per order and has no discount. The inventory update sets both.
    // PersistableInventoryMapper swaps min and max, so they are sent the wrong way round.
    const { items: [inventory] } = await call("GET", `/api/v1/private/product/${sku}/inventory${q}`, admin);
    await call("PUT", `/api/v1/private/product/${id}/inventory/${inventory.id}${q}`, {
      ...admin,
      body: {
        productId: id, quantity: stock, available: true, region: "*",
        productQuantityOrderMin: 10, productQuantityOrderMax: 1,
        prices: [{ id: inventory.prices[0].id, code: "base", defaultPrice: true, price, discountedPrice: offer, descriptions: [] }],
      },
    });
    const picture = await productPicture({ brand, name: generic, pack, form, color, maker: MAKERS[maker] });
    await call("POST", `/api/v1/private/product/${id}/image${q}`, { ...admin, form: filePart(picture, `${sku.toLowerCase()}.png`) });
  }
  console.log(`  ${categoryName}: ${products.length}`);
}

console.log("Staff users");
for (const [email, firstName, lastName, group] of STAFF) {
  await call("POST", `/api/v1/private/user/${q}`, {
    ...admin,
    body: { userName: email, emailAddress: email, firstName, lastName, password: PASSWORD, repeatPassword: PASSWORD, store: STORE, active: true, defaultLanguage: "en", groups: [{ name: group }] },
  });
}

console.log("Customers");
const customerTokens = [];
for (const [email, firstName, lastName, phone, street, postalCode] of CUSTOMERS) {
  const address = { firstName, lastName, phone, address: street, city: "Pune", stateProvince: "Maharashtra", postalCode, country: "IN" };
  const session = await call("POST", `/api/v1/customer/register${q}`, {
    body: { emailAddress: email, password: PASSWORD, repeatPassword: PASSWORD, firstName, lastName, language: "en", billing: address, delivery: address },
  });
  customerTokens.push(session.token);
}

console.log("Sample orders");
const orderIds = [];
const ORDERS = [[0, [["GL-001", 3], ["GL-014", 2]]], [1, [["GL-019", 1]]], [2, [["GL-006", 1], ["GL-007", 2]]], [0, [["GL-040", 1], ["GL-043", 2]]]];
for (const [customer, items] of ORDERS) {
  const [[first, firstQty], ...rest] = items;
  let cart = await call("POST", `/api/v1/cart${q}`, { body: { product: first, quantity: firstQty } });
  for (const [product, quantity] of rest) {
    cart = await call("PUT", `/api/v1/cart/${cart.code}${q}`, { body: { product, quantity } });
  }
  const total = Number(cart.total);
  const amount = (total + (total >= 499 ? 0 : 40)).toFixed(2);
  const order = await call("POST", `/api/v1/auth/cart/${cart.code}/checkout${q}`, {
    token: customerTokens[customer],
    body: { currency: "INR", deliveryMethod: "DELIVERY", payment: { paymentModule: "cod", paymentType: "COD", transactionType: "AUTHORIZECAPTURE", amount } },
  });
  orderIds.push(order.id);
}
// Leave the orders at different steps so the admin has something to move along.
const move = (id, status) => call("PUT", `/api/v1/private/orders/${id}/status${q}`, { ...admin, body: status });
await move(orderIds[1], "PROCESSED");
await move(orderIds[2], "PROCESSED");
await move(orderIds[2], "OUT_FOR_DELIVERY");
await move(orderIds[3], "PROCESSED");
await move(orderIds[3], "OUT_FOR_DELIVERY");
await move(orderIds[3], "DELIVERED");

console.log(`\nDone: ${CATALOGUE.length} categories, ${n} products, ${STAFF.length} staff users, ${CUSTOMERS.length} customers, ${orderIds.length} orders.`);
console.log(`All passwords: ${PASSWORD}`);
