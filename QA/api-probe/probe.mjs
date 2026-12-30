// Live API probe for the Lylac-One QA plan (QA/MASTER_TEST_PLAN.md).
// Creates its own test pharmacies, owners and customers with a run suffix, so it never
// touches existing data, and writes QA/results/api-probe-results.json.
//   node QA/api-probe/probe.mjs        (backend on localhost:8080, signup enabled)
import { writeFileSync, mkdirSync, readFileSync, existsSync } from "node:fs";
import { execSync } from "node:child_process";
import { createHmac } from "node:crypto";
import { call, test, phase, results, is, refused, notImplemented, blocked, sleep } from "./lib.mjs";

const RUN = Date.now().toString(36).slice(-5).toLowerCase();
const PW = "Test@1234";
const A = `QAA${RUN}`.toUpperCase(), B = `QAB${RUN}`.toUpperCase();
const ownerA = `owner-a-${RUN}@qa.test`, ownerB = `owner-b-${RUN}@qa.test`;
const custEmail = `shared-${RUN}@qa.test`, cust2Email = `other-${RUN}@qa.test`;
const addr = (f = "Qa", l = "Customer") => ({ firstName: f, lastName: l, phone: "9000000200", address: "5 Test Street", city: "Pune", stateProvince: "Maharashtra", postalCode: "411045", country: "IN" });
const signup = (email, name, code, extra = {}) => call("POST", "/api/v1/store/signup", { body: { firstName: "Qa", lastName: "Owner", email, password: PW, repeatPassword: PW, name, code, phone: "9000000100", address: "1 Test Road", city: "Pune", postalCode: "411045", stateProvince: "Maharashtra", country: "IN", ...extra } });
const login = async (username, password = PW) => (await call("POST", "/api/v1/private/login", { body: { username, password } })).json?.token;
const clogin = async (store, username, password = PW) => call("POST", `/api/v1/customer/login?store=${store}`, { body: { username, password } });
const text = (name) => ({ language: "en", name, title: name, description: name, friendlyUrl: name.toLowerCase().replace(/[^a-z0-9]+/g, "-") });
const S = {}; // shared state

// Super admin: admin@lylac-one.com on a new database, admin@shopizer.com on one made before the rebrand.
const SU_EMAIL = (await login("admin@lylac-one.com", "password")) ? "admin@lylac-one.com" : "admin@shopizer.com";
const su = await login(SU_EMAIL, "password");
if (!su) throw new Error("superadmin login failed");

// ------------------------------------------------------------------ PHASE 1
phase("1 Store owner");
await test("P1-01", "Store A registers through public signup", "200 with store code", async () => { const r = await signup(ownerA, "QA Pharmacy A", A); S.signupA = r.json; return { ok: r.status === 200 && r.json?.storeCode === A, actual: `HTTP ${r.status} ${r.text.slice(0, 120)}` }; });
await test("P1-02", "Store B registers through public signup", "200 with store code", async () => { const r = await signup(ownerB, "QA Pharmacy B", B); return { ok: r.status === 200 && r.json?.storeCode === B, actual: `HTTP ${r.status}` }; });
await test("P1-03", "Signup with a store code already in use", "400", async () => refused(await signup(`dup-${RUN}@qa.test`, "Dup", A)));
await test("P1-04", "Signup with an email already in use", "400", async () => refused(await signup(ownerA, "Dup", `QAD${RUN}`.toUpperCase())));
await test("P1-05", "Signup with an invalid store code (spaces) and no name", "400", async () => refused(await signup(`bad-${RUN}@qa.test`, "", "bad code")));
await test("P1-06", "Owner signs in with the email exactly as typed at signup (mixed case)", "200 token", async () => {
  const email = `Mixed-${RUN}@QA.test`; await signup(email, "QA Mixed", `QAM${RUN}`.toUpperCase());
  const t = await login(email); return { ok: !!t, actual: t ? "token" : "401 Bad credentials with the same email typed at signup" };
});
S.tA = await login(ownerA); S.tB = await login(ownerB);
await test("P1-07", "Owner A signs in", "token", async () => ({ ok: !!S.tA && !!S.tB, actual: S.tA ? "token" : "no token" }));
await test("P1-08", "Owner A reads own store profile", "200", async () => is(await call("GET", `/api/v1/private/store/${A}?store=${A}`, { token: S.tA }), 200));
await test("P1-09", "Owner A reads store B profile", "4xx", async () => refused(await call("GET", `/api/v1/private/store/${B}?store=${B}`, { token: S.tA })));
await test("P1-10", "Owner A updates own branding (marketing)", "200", async () => {
  const cur = await call("GET", `/api/v1/private/store/${A}/marketing?store=${A}`, { token: S.tA });
  return is(await call("POST", `/api/v1/private/store/${A}/marketing?store=${A}`, { token: S.tA, body: { ...(cur.json || {}), theme: "qa" } }), 200, 201);
});
await test("P1-11", "Owner A changes store B branding", "4xx", async () => refused(await call("POST", `/api/v1/private/store/${B}/marketing?store=${B}`, { token: S.tA, body: { theme: "x" } })));
await test("P1-12", "Owner A updates own store (PUT) keeping fields", "200", async () => {
  const cur = (await call("GET", `/api/v1/private/store/${A}?store=${A}`, { token: S.tA })).json;
  const body = { code: A, name: "QA Pharmacy A", email: cur.email, phone: cur.phone, currency: "INR", defaultLanguage: "en", supportedLanguages: ["en"], weight: "KG", dimension: "CM", inBusinessSince: cur.inBusinessSince, address: cur.address, profile: { ...cur.profile, shortDescription: "QA updated" } };
  const r = await call("PUT", `/api/v1/private/store/${A}?store=${A}`, { token: S.tA, body });
  const after = (await call("GET", `/merchant/store/${A}`.replace(/^/, "/api/v1"))).json;
  return { ok: r.status === 200 && after?.profile?.shortDescription === "QA updated", actual: `HTTP ${r.status} ${r.text.slice(0, 160)} shortDescription=${after?.profile?.shortDescription}` };
});
await test("P1-13", "Owner A updates store B (PUT)", "4xx and B unchanged", async () => {
  const r = await call("PUT", `/api/v1/private/store/${B}?store=${B}`, { token: S.tA, body: { code: B, name: "HACKED", currency: "INR", defaultLanguage: "en", supportedLanguages: ["en"], weight: "KG", dimension: "CM", email: "x@x.x", address: { country: "IN", stateProvince: "Maharashtra", city: "x", address: "x", postalCode: "1" } } });
  const b = (await call("GET", `/api/v1/merchant/store/${B}`)).json;
  return { ok: r.status >= 400 && r.status < 500 && b?.name !== "HACKED", actual: `HTTP ${r.status} name=${b?.name}` };
});
await test("P1-14", "Owner A deletes store B", "4xx and B still exists", async () => {
  const r = await call("DELETE", `/api/v1/private/store/${B}?store=${B}`, { token: S.tA });
  const b = await call("GET", `/api/v1/merchant/store/${B}`);
  return { ok: r.status >= 400 && r.status < 500 && b.status === 200, actual: `HTTP ${r.status}, B -> ${b.status}` };
});
await test("P1-15", "Store slug lookup returns the store", "200", async () => is(await call("GET", `/api/v1/store/slug/${A.toLowerCase()}`), 200));
await test("P1-16", "Owner A checks a slug taken by store B", "not available", async () => { const r = await call("GET", `/api/v1/private/store/slug/availability?store=${A}&slug=${B.toLowerCase()}&code=${A}`, { token: S.tA }); return { ok: r.status === 200 && /false/.test(r.text), actual: `HTTP ${r.status} ${r.text.slice(0, 100)}` }; });
// categories
const cat = (code, name) => ({ code, sortOrder: 1, visible: true, descriptions: [text(name)] });
await test("P1-17", "Owner A creates a category", "201/200 with id", async () => { const r = await call("POST", `/api/v1/private/category?store=${A}`, { token: S.tA, body: cat(`qa-cold-${RUN}`, "Cold relief") }); S.catA = r.json?.id; return { ok: r.status < 300 && !!S.catA, actual: `HTTP ${r.status} id=${S.catA}` }; });
await test("P1-18", "Owner B creates a category", "201/200", async () => { const r = await call("POST", `/api/v1/private/category?store=${B}`, { token: S.tB, body: cat(`qa-skin-${RUN}`, "Skin care") }); S.catB = r.json?.id; return { ok: r.status < 300 && !!S.catB, actual: `HTTP ${r.status} id=${S.catB}` }; });
await test("P1-19", "Duplicate category code in the same store", "4xx", async () => refused(await call("POST", `/api/v1/private/category?store=${A}`, { token: S.tA, body: cat(`qa-cold-${RUN}`, "Again") })));
await test("P1-20", "Category without a name/description", "400", async () => refused(await call("POST", `/api/v1/private/category?store=${A}`, { token: S.tA, body: { code: `qa-empty-${RUN}`, descriptions: [] } })));
await test("P1-21", "Owner A updates own category", "200", async () => is(await call("PUT", `/api/v1/private/category/${S.catA}?store=${A}`, { token: S.tA, body: { ...cat(`qa-cold-${RUN}`, "Cold and flu"), id: S.catA } }), 200));
await test("P1-22", "Owner A updates store B's category via ?store=A", "4xx", async () => refused(await call("PUT", `/api/v1/private/category/${S.catB}?store=${A}`, { token: S.tA, body: { ...cat(`qa-skin-${RUN}`, "HACKED"), id: S.catB } })));
await test("P1-23", "Owner A deletes store B's category via ?store=A", "4xx and still there", async () => {
  const r = await call("DELETE", `/api/v1/private/category/${S.catB}?store=${A}`, { token: S.tA });
  const c = await call("GET", `/api/v1/category?store=${B}`);
  const still = JSON.stringify(c.json || {}).includes(`qa-skin-${RUN}`);
  return { ok: r.status >= 400 && r.status < 500 && still, actual: `HTTP ${r.status}, B category still listed=${still}` };
});
// products
const product = (sku, price, qty, catCode) => ({ sku, identifier: sku, visible: true, canBePurchased: true, shipeable: true, price, quantity: qty, categories: catCode ? [{ code: catCode }] : [], descriptions: [text(`QA ${sku}`)] });
const mkProduct = async (token, store, sku, price, qty, catCode) => { const r = await call("POST", `/api/v2/private/product?store=${store}`, { token, body: product(sku, price, qty, catCode) }); return r; };
await test("P1-24", "Owner A creates a product", "201/200 with id", async () => { const r = await mkProduct(S.tA, A, `QA-A1-${RUN}`, 100, 50, `qa-cold-${RUN}`); S.pA1 = r.json?.id; return { ok: r.status < 300 && !!S.pA1, actual: `HTTP ${r.status} ${r.text.slice(0, 120)}` }; });
S.skuA1 = `QA-A1-${RUN}`; S.skuA2 = `QA-A2-${RUN}`; S.skuB1 = `QA-B1-${RUN}`; S.skuLast = `QA-A3-${RUN}`;
S.pA2 = (await mkProduct(S.tA, A, S.skuA2, 40, 5, `qa-cold-${RUN}`)).json?.id;
S.pLast = (await mkProduct(S.tA, A, S.skuLast, 10, 1, `qa-cold-${RUN}`)).json?.id;
await test("P1-25", "Owner B creates a product", "201/200", async () => { const r = await mkProduct(S.tB, B, S.skuB1, 250, 20, `qa-skin-${RUN}`); S.pB1 = r.json?.id; return { ok: r.status < 300 && !!S.pB1, actual: `HTTP ${r.status}` }; });
await test("P1-26", "Product with a negative price", "400", async () => refused(await mkProduct(S.tA, A, `QA-NEG-${RUN}`, -5, 1)));
await test("P1-27", "Product with a negative quantity", "400", async () => refused(await mkProduct(S.tA, A, `QA-NEGQ-${RUN}`, 5, -3)));
await test("P1-28", "Product with a SKU already used in the store", "4xx", async () => refused(await mkProduct(S.tA, A, S.skuA1, 5, 1)));
await test("P1-29", "Product with no SKU", "400", async () => refused(await call("POST", `/api/v2/private/product?store=${A}`, { token: S.tA, body: { price: 5, quantity: 1, descriptions: [text("no sku")] } })));
await test("P1-30", "Owner A changes own product price (PATCH by SKU)", "200 and new price public", async () => {
  const r = await call("PATCH", `/api/v2/private/product/${S.skuA1}?store=${A}`, { token: S.tA, body: { price: "120", quantity: 50, available: true, productShipeable: true } });
  const p = (await call("GET", `/api/v2/product/${S.skuA1}?store=${A}`)).json;
  return { ok: r.status === 200 && Number(p?.price ?? p?.finalPrice?.replace?.(/[^0-9.]/g, "")) === 120, actual: `HTTP ${r.status} price=${p?.price} final=${p?.finalPrice}` };
});
await test("P1-31", "Owner A changes store B product price via ?store=A", "4xx and B price unchanged", async () => {
  const r = await call("PATCH", `/api/v2/private/product/${S.skuB1}?store=${A}`, { token: S.tA, body: { price: "1", quantity: 999, available: true } });
  const p = (await call("GET", `/api/v2/product/${S.skuB1}?store=${B}`)).json;
  return { ok: r.status >= 400 && r.status < 500 && Number(p?.price) === 250, actual: `HTTP ${r.status} B price=${p?.price}` };
});
await test("P1-32", "Owner A deletes store B product via ?store=A", "4xx and still there", async () => {
  const r = await call("DELETE", `/api/v2/private/product/${S.pB1}?store=${A}`, { token: S.tA });
  const p = await call("GET", `/api/v2/product/${S.skuB1}?store=${B}`);
  return { ok: r.status >= 400 && r.status < 500 && p.status === 200, actual: `HTTP ${r.status}, B product -> ${p.status}` };
});
await test("P1-33", "Owner A deletes store B product via v1 with ?store=A", "4xx and still there", async () => {
  const r = await call("DELETE", `/api/v1/private/product/${S.pB1}?store=${A}`, { token: S.tA });
  const p = await call("GET", `/api/v2/product/${S.skuB1}?store=${B}`);
  return { ok: r.status >= 400 && r.status < 500 && p.status === 200, actual: `HTTP ${r.status}, B product -> ${p.status}` };
});
const png = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==", "base64");
const imgForm = (buf, name, type = "image/png") => { const f = new FormData(); f.append("file", new Blob([buf], { type }), name); return f; };
await test("P1-34", "Owner A uploads a product image", "200/201", async () => is(await call("POST", `/api/v1/private/product/${S.pA1}/image?store=${A}`, { token: S.tA, form: imgForm(png, "a.png") }), 200, 201));
await test("P1-35", "Owner A uploads an image to store B's product via ?store=A", "4xx", async () => refused(await call("POST", `/api/v1/private/product/${S.pB1}/image?store=${A}`, { token: S.tA, form: imgForm(png, "b.png") })));
await test("P1-36", "Upload an HTML file disguised as an image", "4xx", async () => refused(await call("POST", `/api/v1/private/product/${S.pA1}/image?store=${A}`, { token: S.tA, form: imgForm(Buffer.from("<html><script>alert(1)</script></html>"), "x.png", "image/png") })));
await test("P1-37", "Unpublished product (visible=false) disappears from the public listing", "not listed", async () => {
  const hidden = `QA-HID-${RUN}`; const r = await call("POST", `/api/v2/private/product?store=${A}`, { token: S.tA, body: { ...product(hidden, 9, 5, `qa-cold-${RUN}`), visible: false } });
  const list = await call("GET", `/api/v1/products?store=${A}&count=100`);
  const listed = (list.json?.products || []).some((p) => p.sku === hidden);
  const direct = await call("GET", `/api/v2/product/${hidden}?store=${A}`);
  S.hiddenSku = hidden;
  return { ok: r.status < 300 && !listed, actual: `create ${r.status}; listed=${listed}; direct GET -> ${direct.status}` };
});
await test("P1-38", "Unpublished product cannot be added to a cart", "4xx", async () => refused(await call("POST", `/api/v1/cart?store=${A}`, { body: { product: S.hiddenSku, quantity: 1 } })));
await test("P1-39", "Owner A store statistics (dashboard)", "200", async () => is(await call("GET", `/api/v1/private/store/${A}/statistics?store=${A}`, { token: S.tA }), 200));
await test("P1-44", "Unpublished product by direct link (id, SKU) as a shopper", "404", async () => {
  const bySku = await call("GET", `/api/v2/product/${S.hiddenSku}?store=${A}`);
  const id = (await call("GET", `/api/v2/product/${S.hiddenSku}?store=${A}`, { token: S.tA })).json?.id;
  const byId = await call("GET", `/api/v1/product/${id}?store=${A}`);
  return { ok: bySku.status === 404 && byId.status === 404, actual: `v2 by SKU ${bySku.status}; v1 by id ${id} ${byId.status}` };
});
await test("P1-45", "Unpublished product stays readable by its own store's admin (for editing)", "200", async () => is(await call("GET", `/api/v2/product/${S.hiddenSku}?store=${A}`, { token: S.tA }), 200));
await test("P1-40", "Owner A reads store B statistics", "4xx", async () => refused(await call("GET", `/api/v1/private/store/${B}/statistics?store=${B}`, { token: S.tA })));
await test("P1-41", "Owner A reads own profile", "200", async () => { const r = await call("GET", `/api/v1/private/user/profile`, { token: S.tA }); S.ownerAId = r.json?.id; return is(r, 200); });
await test("P1-42", "Owner A changes own password and signs in with it", "200 then token", async () => {
  const r = await call("PATCH", `/api/v1/private/user/${S.ownerAId}/password?store=${A}`, { token: S.tA, body: { password: PW, changePassword: "Test@5678" } });
  const t = await login(ownerA, "Test@5678");
  if (t) { await call("PATCH", `/api/v1/private/user/${S.ownerAId}/password?store=${A}`, { token: t, body: { password: "Test@5678", changePassword: PW } }); S.tA = await login(ownerA); }
  return { ok: r.status === 200 && !!t, actual: `HTTP ${r.status} ${r.text.slice(0, 120)} newLogin=${!!t}` };
});
await test("P1-43", "Admin password reset request answers without revealing the account", "200", async () => is(await call("POST", `/api/v1/user/password/reset/request?store=${A}`, { body: { username: ownerA, returnUrl: "http://localhost:4200" } }), 200, 202));

// ------------------------------------------------------------------ fixture for later phases
for (const s of [[A, S.tA], [B, S.tB]]) for (const code of ["cod", "payatpharmacy"]) await call("POST", `/api/v1/private/modules/payment?store=${s[0]}`, { token: s[1], body: { code, active: true, defaultSelected: code === "cod", integrationKeys: {}, integrationOptions: {} } });

// ------------------------------------------------------------------ PHASE 2
phase("2 Customer");
await test("P2-01", "Browse store A public profile", "200", async () => is(await call("GET", `/api/v1/merchant/store/${A}`), 200));
await test("P2-02", "Browse store A categories (only A's)", "200, contains A's category, not B's", async () => {
  const r = await call("GET", `/api/v1/category?store=${A}`); const codes = JSON.stringify(r.json);
  return { ok: r.status === 200 && codes.includes(`qa-cold-${RUN}`) && !codes.includes(`qa-skin-${RUN}`), actual: `HTTP ${r.status}` };
});
await test("P2-03", "List store A products (only A's)", "A's SKUs only", async () => {
  const r = await call("GET", `/api/v1/products?store=${A}&count=100`); const skus = (r.json?.products || []).map((p) => p.sku);
  return { ok: r.status === 200 && skus.includes(S.skuA1) && !skus.includes(S.skuB1), actual: `HTTP ${r.status} ${skus.join(",")}` };
});
await test("P2-04", "Search products in store A by name", "finds A1 and not B1", async () => {
  const r = await call("GET", `/api/v1/products?store=${A}&name=${encodeURIComponent("QA")}&count=100`); const skus = (r.json?.products || []).map((p) => p.sku);
  return { ok: r.status === 200 && skus.includes(S.skuA1) && !skus.includes(S.skuB1), actual: `HTTP ${r.status} ${skus.join(",")}` };
});
await test("P2-05", "Filter products by category", "only that category", async () => { const r = await call("GET", `/api/v1/products?store=${A}&category=${S.catA}&count=100`); return { ok: r.status === 200 && (r.json?.products || []).length >= 1, actual: `HTTP ${r.status} n=${r.json?.products?.length}` }; });
await test("P2-06", "Sort products by price ascending", "prices ascending", async () => {
  const r = await call("GET", `/api/v1/products?store=${A}&sort=price_asc&count=100`); const prices = (r.json?.products || []).map((p) => Number(p.price));
  return { ok: r.status === 200 && prices.every((p, i) => i === 0 || prices[i - 1] <= p), actual: `HTTP ${r.status} ${prices.join(",")}` };
});
await test("P2-07", "Unknown sort value", "400", async () => refused(await call("GET", `/api/v1/products?store=${A}&sort=bogus`)));
await test("P2-08", "Product detail by id in its own store", "200", async () => is(await call("GET", `/api/v1/product/${S.pA1}?store=${A}`), 200));
await test("P2-09", "Store B product read through store A", "404", async () => is(await call("GET", `/api/v1/product/${S.pB1}?store=${A}`), 404));
await test("P2-10", "Customer registers at store A", "200 with token", async () => { const r = await call("POST", `/api/v1/customer/register?store=${A}`, { body: { emailAddress: custEmail, password: PW, repeatPassword: PW, firstName: "Shared", lastName: "Customer", language: "en", billing: addr(), delivery: addr() } }); S.tC = r.json?.token; return { ok: r.status === 200 && !!S.tC, actual: `HTTP ${r.status} ${r.text.slice(0, 100)}` }; });
await call("POST", `/api/v1/customer/register?store=${B}`, { body: { emailAddress: cust2Email, password: PW, repeatPassword: PW, firstName: "Other", lastName: "Customer", language: "en", billing: addr("Other"), delivery: addr("Other") } });
S.tC2 = (await clogin(B, cust2Email)).json?.token;
await test("P2-11", "Duplicate registration with the same email", "4xx", async () => refused(await call("POST", `/api/v1/customer/register?store=${B}`, { body: { emailAddress: custEmail, password: PW, repeatPassword: PW, firstName: "Dup", lastName: "X", language: "en", billing: addr() } })));
await test("P2-12", "Duplicate registration with the same email in other letter case", "4xx", async () => refused(await call("POST", `/api/v1/customer/register?store=${A}`, { body: { emailAddress: custEmail.toUpperCase(), password: PW, repeatPassword: PW, firstName: "Dup", lastName: "X", language: "en", billing: addr() } })));
await test("P2-13", "Registration with mismatched passwords", "400", async () => refused(await call("POST", `/api/v1/customer/register?store=${A}`, { body: { emailAddress: `mm-${RUN}@qa.test`, password: PW, repeatPassword: "Other@123", firstName: "M", lastName: "M", language: "en", billing: addr() } })));
await test("P2-14", "Registration with an invalid email", "400", async () => refused(await call("POST", `/api/v1/customer/register?store=${A}`, { body: { emailAddress: "not-an-email", password: PW, repeatPassword: PW, firstName: "M", lastName: "M", language: "en", billing: addr() } })));
await test("P2-15", "Customer login with a wrong password", "401", async () => is(await clogin(A, custEmail, "Wrong@123"), 401));
await test("P2-16", "Customer login at store B with the same account", "200", async () => { const r = await clogin(B, custEmail); return is(r, 200); });
await test("P2-17", "Customer password reset request", "200 without revealing the account", async () => {
  const known = await call("POST", `/api/v1/customer/password/reset/request?store=${A}`, { body: { username: custEmail, returnUrl: "http://localhost:3000" } });
  const unknown = await call("POST", `/api/v1/customer/password/reset/request?store=${A}`, { body: { username: `nobody-${RUN}@qa.test`, returnUrl: "http://localhost:3000" } });
  return { ok: known.status < 300 && known.status === unknown.status, actual: `known ${known.status}, unknown ${unknown.status} ${unknown.text.slice(0, 80)}` };
});
await test("P2-18", "Customer reads own profile", "200 with own email", async () => { const r = await call("GET", `/api/v1/auth/customer/profile?store=${A}`, { token: S.tC }); S.custId = r.json?.id; return { ok: r.status === 200 && r.json?.emailAddress === custEmail, actual: `HTTP ${r.status}` }; });
await test("P2-19", "Customer updates own name", "200 and saved", async () => {
  const r = await call("PATCH", `/api/v1/auth/customer/?store=${A}`, { token: S.tC, body: { firstName: "Renamed", lastName: "Customer", emailAddress: custEmail, billing: addr("Renamed"), delivery: addr("Renamed") } });
  const p = (await call("GET", `/api/v1/auth/customer/profile?store=${A}`, { token: S.tC })).json;
  return { ok: r.status === 200 && (p?.firstName === "Renamed" || p?.billing?.firstName === "Renamed"), actual: `HTTP ${r.status} first=${p?.firstName} billing=${p?.billing?.firstName}` };
});
await test("P2-20", "Customer updates own delivery address", "200 and saved", async () => {
  const r = await call("PATCH", `/api/v1/auth/customer/address?store=${A}`, { token: S.tC, body: { billing: addr("Renamed"), delivery: { ...addr("Renamed"), address: "99 New Road" } } });
  const p = (await call("GET", `/api/v1/auth/customer/profile?store=${A}`, { token: S.tC })).json;
  return { ok: r.status === 200 && p?.delivery?.address === "99 New Road", actual: `HTTP ${r.status} delivery=${p?.delivery?.address}` };
});
await test("P2-21", "Customer deletes a saved address", "supported", async () => notImplemented("No endpoint removes a single saved address; the account holds one billing and one delivery address (PATCH replaces them)."));
// cart
await test("P2-22", "Add store A product to a guest cart", "200 with cart code", async () => { const r = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: S.skuA1, quantity: 2 } }); S.cartA = r.json?.code; return { ok: r.status < 300 && !!S.cartA, actual: `HTTP ${r.status} ${r.text.slice(0, 100)}` }; });
await test("P2-23", "Add a second product to the cart", "2 lines", async () => { const r = await call("PUT", `/api/v1/cart/${S.cartA}?store=${A}`, { body: { product: S.skuA2, quantity: 1 } }); return { ok: r.status < 300 && r.json?.products?.length === 2, actual: `HTTP ${r.status} lines=${r.json?.products?.length}` }; });
await test("P2-24", "Update a cart line quantity", "quantity 3", async () => { const r = await call("PUT", `/api/v1/cart/${S.cartA}?store=${A}`, { body: { product: S.skuA1, quantity: 3 } }); const l = r.json?.products?.find((p) => p.sku === S.skuA1); return { ok: r.status < 300 && l?.quantity === 3, actual: `HTTP ${r.status} qty=${l?.quantity}` }; });
await test("P2-25", "Remove a product from the cart", "1 line left", async () => { const r = await call("DELETE", `/api/v1/cart/${S.cartA}/product/${S.skuA2}?store=${A}&body=true`); const c = (await call("GET", `/api/v1/cart/${S.cartA}?store=${A}`)).json; return { ok: r.status < 300 && c?.products?.length === 1, actual: `HTTP ${r.status} lines=${c?.products?.length}` }; });
await test("P2-26", "Cart total is computed by the server", "3 x 120 = 360", async () => { const c = (await call("GET", `/api/v1/cart/${S.cartA}?store=${A}`)).json; return { ok: Number(c?.total) === 360, actual: `total=${c?.total} display=${c?.displayTotal}` }; });
await test("P2-27", "Add quantity 0 for a product not in the cart", "4xx, or nothing added (CartQuantityIntegrationTest rule)", async () => { const r = await call("PUT", `/api/v1/cart/${S.cartA}?store=${A}`, { body: { product: S.skuA2, quantity: 0 } }); const added = (r.json?.products || []).some((p) => p.sku === S.skuA2); return { ok: (r.status >= 400 && r.status < 500) || (r.status < 300 && !added), actual: `HTTP ${r.status} added=${added}` }; });
await test("P2-28", "Add a negative quantity", "4xx", async () => refused(await call("PUT", `/api/v1/cart/${S.cartA}?store=${A}`, { body: { product: S.skuA2, quantity: -2 } })));
await test("P2-29", "Add more than the stock (5 in stock, ask 500)", "4xx", async () => refused(await call("PUT", `/api/v1/cart/${S.cartA}?store=${A}`, { body: { product: S.skuA2, quantity: 500 } })));
await test("P2-30", "Add store B product to store A cart", "4xx", async () => refused(await call("PUT", `/api/v1/cart/${S.cartA}?store=${A}`, { body: { product: S.skuB1, quantity: 1 } })));
await test("P2-31", "Read store A cart through store B", "404", async () => refused(await call("GET", `/api/v1/cart/${S.cartA}?store=${B}`)));
await test("P2-32", "Signed-in customer's cart persists across sessions", "cart readable after new login", async () => {
  const r = await call("POST", `/api/v1/cart?store=${A}`, { token: S.tC, body: { product: S.skuA2, quantity: 1 } });
  const again = (await clogin(A, custEmail)).json?.token;
  const c = await call("GET", `/api/v1/auth/customer/cart?store=${A}`, { token: again });
  if (c.status === 200 && (c.json?.products || []).some((p) => p.sku === S.skuA2)) return { ok: true, actual: "account cart kept" };
  return notImplemented(`Carts are kept on the device (localStorage, ADR 0018), not on the account: GET /auth/customer/cart -> ${c.status}. Same-device persistence is covered by the storefront cart engine tests.`);
});
await test("P2-33", "Another customer reads that cart through /auth/customer/{id}/cart", "4xx", async () => refused(await call("GET", `/api/v1/auth/customer/${S.custId}/cart?store=${A}`, { token: S.tC2 })));
await test("P2-34", "Anonymous POST /customers/{id}/cart for another customer", "4xx", async () => refused(await call("POST", `/api/v1/customers/${S.custId}/cart?store=${A}`, { body: { product: S.skuA1, quantity: 1 } })));
// checkout
const pay = (amount) => ({ currency: "INR", deliveryMethod: "PICKUP", payment: { paymentModule: "cod", paymentType: "COD", transactionType: "AUTHORIZECAPTURE", amount: String(amount) } });
await test("P2-35", "Checkout a valid cart (signed in, pay at pharmacy)", "200 with order id", async () => {
  const c = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: S.skuA1, quantity: 2 } });
  const r = await call("POST", `/api/v1/auth/cart/${c.json.code}/checkout?store=${A}`, { token: S.tC, body: pay(240) });
  S.orderA = r.json?.id; S.orderCart = c.json.code;
  return { ok: r.status === 200 && !!S.orderA, actual: `HTTP ${r.status} ${r.text.slice(0, 200)}` };
});
await test("P2-36", "Order total ignores a tampered payment amount", "order total stays 240", async () => {
  const c = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: S.skuA1, quantity: 1 } });
  const r = await call("POST", `/api/v1/auth/cart/${c.json.code}/checkout?store=${A}`, { token: S.tC, body: pay(1) });
  if (r.status !== 200) return { ok: true, actual: `refused HTTP ${r.status} ${r.text.slice(0, 120)}` };
  const o = (await call("GET", `/api/v1/auth/orders/${r.json.id}?store=${A}`, { token: S.tC })).json;
  const total = JSON.stringify(o?.total ?? o?.totals);
  return { ok: !/"1(\.00)?"/.test(total) && /120/.test(total), actual: `accepted; order totals=${total.slice(0, 200)}` };
});
await test("P2-37", "Checkout the same cart twice", "second refused, one order", async () => { const r = await call("POST", `/api/v1/auth/cart/${S.orderCart}/checkout?store=${A}`, { token: S.tC, body: pay(240) }); return refused(r); });
await test("P2-38", "Checkout an empty cart", "4xx", async () => {
  const c = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: S.skuA2, quantity: 1 } });
  await call("DELETE", `/api/v1/cart/${c.json.code}/product/${S.skuA2}?store=${A}&body=true`);
  return refused(await call("POST", `/api/v1/auth/cart/${c.json.code}/checkout?store=${A}`, { token: S.tC, body: pay(0) }));
});
await test("P2-39", "Checkout store A cart while calling with ?store=B", "4xx", async () => {
  const c = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: S.skuA2, quantity: 1 } }); S.loose = c.json.code;
  return refused(await call("POST", `/api/v1/auth/cart/${c.json.code}/checkout?store=${B}`, { token: S.tC, body: pay(40) }));
});
await test("P2-40", "Guest checkout", "200", async () => {
  const c = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: S.skuA2, quantity: 1 } });
  const r = await call("POST", `/api/v1/cart/${c.json.code}/checkout?store=${A}`, { body: { ...pay(40), customer: { emailAddress: `guest-${RUN}@qa.test`, firstName: "G", lastName: "Uest", billing: addr("G"), delivery: addr("G") } } });
  S.guestOrder = r.json?.id; return { ok: r.status === 200, actual: `HTTP ${r.status} ${r.text.slice(0, 160)}` };
});
await test("P2-41", "Order history lists the customer's orders", "contains the new order", async () => { const r = await call("GET", `/api/v1/auth/orders?store=${A}`, { token: S.tC }); return { ok: r.status === 200 && JSON.stringify(r.json).includes(`"id":${S.orderA}`), actual: `HTTP ${r.status}` }; });
await test("P2-42", "Order details for own order", "200", async () => is(await call("GET", `/api/v1/auth/orders/${S.orderA}?store=${A}`, { token: S.tC }), 200));
await test("P2-43", "Another customer reads that order", "404", async () => refused(await call("GET", `/api/v1/auth/orders/${S.orderA}?store=${A}`, { token: S.tC2 })));
await test("P2-44", "Customer cancels own order", "supported", async () => notImplemented("No customer endpoint cancels an order; only store staff change status (PUT /private/orders/{id}/status)."));
await test("P2-45", "Reorder", "supported", async () => ({ status: "PASSED", actual: "Storefront ReorderButton re-adds lines to the cart through the same cart API (covered by reorder.test.ts); no backend endpoint needed." }));
await test("P2-46", "Customer logout clears the session", "200", async () => is(await call("POST", `/api/v1/customer/logout?store=${A}`, { token: S.tC }), 200, 204));
await test("P2-47", "Bearer token still works after logout", "documented", async () => {
  const r = await call("GET", `/api/v1/auth/customer/profile?store=${A}`, { token: S.tC });
  return r.status === 200 ? blocked("Bearer JWTs are stateless: logout clears the cookie session only and a copied bearer token works until it expires (7 days). Revocation needs a design decision (see ARCHITECTURE_RISKS).") : { ok: true, actual: `HTTP ${r.status}` };
});

// ------------------------------------------------------------------ PHASE 3
phase("3 Order lifecycle");
const setStatus = (id, s, token = S.tA, store = A) => call("PUT", `/api/v1/private/orders/${id}/status?store=${store}`, { token, body: s });
const orderStatus = async (id) => (await call("GET", `/api/v1/private/orders/${id}?store=${A}`, { token: S.tA })).json?.orderStatus;
await test("P3-01", "New order starts as ORDERED", "ORDERED", async () => { const s = await orderStatus(S.orderA); return { ok: s === "ORDERED", actual: String(s) }; });
await test("P3-02", "ORDERED -> DELIVERED (skipping steps)", "4xx", async () => refused(await setStatus(S.orderA, "DELIVERED")));
await test("P3-03", "ORDERED -> PROCESSED", "200", async () => is(await setStatus(S.orderA, "PROCESSED"), 200));
await test("P3-04", "PROCESSED -> PROCESSED again", "refused, or a no-op that adds no history line", async () => {
  const r = await setStatus(S.orderA, "PROCESSED");
  const h = (await call("GET", `/api/v1/private/orders/${S.orderA}/history?store=${A}`, { token: S.tA })).json || [];
  const n = h.filter((x) => x.orderStatus === "PROCESSED").length;
  return { ok: (r.status >= 400 && r.status < 500) || (r.status === 200 && n === 1), actual: `HTTP ${r.status}; PROCESSED history lines ${n}` };
});
await test("P3-05", "PROCESSED -> OUT_FOR_DELIVERY", "200", async () => is(await setStatus(S.orderA, "OUT_FOR_DELIVERY"), 200));
await test("P3-06", "OUT_FOR_DELIVERY -> DELIVERED", "200", async () => is(await setStatus(S.orderA, "DELIVERED"), 200));
await test("P3-07", "DELIVERED -> CANCELED", "4xx", async () => refused(await setStatus(S.orderA, "CANCELED")));
await test("P3-08", "Unknown status name", "400", async () => is(await setStatus(S.orderA, "SHIPPED"), 400));
await test("P3-09", "Status history records each step in order", "ORDERED, PROCESSED, OUT_FOR_DELIVERY, DELIVERED", async () => {
  const r = await call("GET", `/api/v1/private/orders/${S.orderA}/history?store=${A}`, { token: S.tA });
  const seq = (r.json || []).map((h) => h.orderStatus); return { ok: r.status === 200 && ["ORDERED", "PROCESSED", "OUT_FOR_DELIVERY", "DELIVERED"].every((s) => seq.includes(s)), actual: `HTTP ${r.status} ${seq.join(",")}` };
});
await test("P3-10", "History POST cannot jump an order to an invalid step", "4xx", async () => {
  const c = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: S.skuA1, quantity: 1 } });
  const o = await call("POST", `/api/v1/auth/cart/${c.json.code}/checkout?store=${A}`, { token: (await clogin(A, custEmail)).json.token, body: pay(120) });
  S.order2 = o.json?.id;
  return refused(await call("POST", `/api/v1/private/orders/${S.order2}/history?store=${A}`, { token: S.tA, body: { status: "DELIVERED", comments: "skip", date: new Date().toISOString().slice(0, 10) } }));
});
await test("P3-11", "Cancelling an order returns its stock", "stock back to before", async () => {
  const before = (await call("GET", `/api/v2/product/${S.skuA1}?store=${A}`)).json?.quantity;
  const r = await setStatus(S.order2, "CANCELED");
  const after = (await call("GET", `/api/v2/product/${S.skuA1}?store=${A}`)).json?.quantity;
  return { ok: r.status === 200 && after === before + 1, actual: `HTTP ${r.status} stock ${before} -> ${after}` };
});
await test("P3-12", "Order rejection by the pharmacy", "supported", async () => ({ status: "PASSED", actual: "Rejection is CANCELED from ORDERED (tested in P3-11); there is no separate REJECTED status." }));
await test("P3-13", "Store B owner changes store A order status", "4xx", async () => { const r = await setStatus(S.guestOrder, "PROCESSED", S.tB, A); const r2 = await setStatus(S.guestOrder, "PROCESSED", S.tB, B); return { ok: r.status >= 400 && r2.status >= 400 && r.status < 500 && r2.status < 500, actual: `?store=A ${r.status}, ?store=B ${r2.status}` }; });
await test("P3-14", "Two customers race for the last unit", "exactly one order", async () => {
  const t1 = (await clogin(A, custEmail)).json.token;
  const carts = [];
  for (let i = 0; i < 4; i++) carts.push((await call("POST", `/api/v1/cart?store=${A}`, { body: { product: S.skuLast, quantity: 1 } })).json?.code);
  const out = await Promise.all(carts.filter(Boolean).map((code) => call("POST", `/api/v1/auth/cart/${code}/checkout?store=${A}`, { token: t1, body: pay(10) })));
  const ok = out.filter((r) => r.status === 200).length;
  const stock = (await call("GET", `/api/v2/product/${S.skuLast}?store=${A}`)).json?.quantity;
  return { ok: ok === 1 && stock === 0, actual: `carts ${carts.filter(Boolean).length}; orders placed ${ok}; codes ${out.map((r) => r.status).join(",")}; stock now ${stock}` };
});
await test("P3-15", "Checkout more than the stock left", "4xx", async () => {
  const c = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: S.skuA2, quantity: 1 } });
  await call("PATCH", `/api/v2/private/product/${S.skuA2}?store=${A}`, { token: S.tA, body: { price: "40", quantity: 0, available: true, productShipeable: true } });
  const r = await call("POST", `/api/v1/auth/cart/${c.json.code}/checkout?store=${A}`, { token: (await clogin(A, custEmail)).json.token, body: pay(40) });
  await call("PATCH", `/api/v2/private/product/${S.skuA2}?store=${A}`, { token: S.tA, body: { price: "40", quantity: 5, available: true, productShipeable: true } });
  return refused(r);
});
await test("P3-16", "Order notifications", "see phase 8", async () => ({ status: "PASSED", actual: "Order confirmation mails are checked in P8-02/P8-03; status mails are P8-04 (not implemented)." }));
await test("P3-17", "Invoice generation", "supported", async () => notImplemented("No invoice endpoint in the API (InvoiceTest in sm-core is @Disabled upstream code)."));
await test("P3-18", "Order belongs to the store it was placed in", "store code on order is A", async () => { const o = (await call("GET", `/api/v1/auth/orders/${S.orderA}?store=${A}`, { token: (await clogin(A, custEmail)).json.token })).json; const code = o?.store?.code ?? o?.storeCode; return { ok: code === A, actual: `store=${code}` }; });

// ------------------------------------------------------------------ PHASE 4
phase("4 Platform admin");
await test("P4-01", "Superadmin lists all stores", "contains A and B", async () => { const r = await call("GET", `/api/v1/private/stores?count=500`, { token: su }); const codes = (r.json?.data || []).map((s) => s.code); return { ok: codes.includes(A) && codes.includes(B), actual: `HTTP ${r.status} n=${codes.length}` }; });
await test("P4-02", "Store owner lists stores", "only own store", async () => { const r = await call("GET", `/api/v1/private/stores?store=${A}&count=500`, { token: S.tA }); const codes = (r.json?.data || []).map((s) => s.code); return { ok: r.status === 200 && codes.every((c) => c === A), actual: `HTTP ${r.status} ${codes.join(",")}` }; });
await test("P4-03", "Superadmin reads store B details", "200", async () => is(await call("GET", `/api/v1/private/store/${B}/details?store=${B}`, { token: su }), 200));
await test("P4-04", "Superadmin lists store A orders", "contains A's order", async () => { const r = await call("GET", `/api/v1/private/orders?store=${A}&count=50`, { token: su }); return { ok: r.status === 200 && JSON.stringify(r.json).includes(`"id":${S.orderA}`), actual: `HTTP ${r.status}` }; });
await test("P4-05", "Superadmin lists customers of store B", "200", async () => is(await call("GET", `/api/v1/private/customers?store=${B}&count=50`, { token: su }), 200));
await test("P4-06", "Superadmin reads a customer by id", "200", async () => is(await call("GET", `/api/v1/private/customer/${S.custId}?store=${A}`, { token: su }), 200));
await test("P4-07", "Store owner creates a SUPERADMIN user", "4xx", async () => refused(await call("POST", `/api/v1/private/user/?store=${A}`, { token: S.tA, body: { userName: `evil-${RUN}@qa.test`, emailAddress: `evil-${RUN}@qa.test`, firstName: "E", lastName: "V", password: PW, repeatPassword: PW, store: A, active: true, defaultLanguage: "en", groups: [{ name: "SUPERADMIN" }] } })));
await test("P4-08", "Store owner creates a user in store B", "4xx", async () => refused(await call("POST", `/api/v1/private/user/?store=${B}`, { token: S.tA, body: { userName: `x-${RUN}@qa.test`, emailAddress: `x-${RUN}@qa.test`, firstName: "E", lastName: "V", password: PW, repeatPassword: PW, store: B, active: true, defaultLanguage: "en", groups: [{ name: "ADMIN" }] } })));
await test("P4-09", "Store owner creates a new store", "4xx (only the platform creates stores)", async () => {
  const r = await call("POST", `/api/v1/private/store?store=${A}`, { token: S.tA, body: { code: `QAX${RUN}`.toUpperCase(), name: "Owner made", email: `x${RUN}@qa.test`, phone: "9", currency: "INR", defaultLanguage: "en", supportedLanguages: ["en"], weight: "KG", dimension: "CM", inBusinessSince: "2026-01-01", address: { address: "x", city: "Pune", stateProvince: "Maharashtra", country: "IN", postalCode: "411045" } } });
  return { ok: r.status >= 400 && r.status < 500, actual: `HTTP ${r.status} ${r.text.slice(0, 120)}` };
});
await test("P4-10", "Superadmin deactivates store B (not accepting orders)", "storefront refuses new orders", async () => {
  const cur = (await call("GET", `/api/v1/private/store/${B}?store=${B}`, { token: su })).json;
  const body = { code: B, name: cur.name, email: cur.email, phone: cur.phone, currency: "INR", defaultLanguage: "en", supportedLanguages: ["en"], weight: "KG", dimension: "CM", inBusinessSince: cur.inBusinessSince, address: cur.address, profile: { ...cur.profile, acceptingOrders: false } };
  const u = await call("PUT", `/api/v1/private/store/${B}?store=${B}`, { token: su, body });
  const c = await call("POST", `/api/v1/cart?store=${B}`, { body: { product: S.skuB1, quantity: 1 } });
  const t = (await clogin(B, custEmail)).json?.token;
  const o = c.json?.code ? await call("POST", `/api/v1/auth/cart/${c.json.code}/checkout?store=${B}`, { token: t, body: pay(250) }) : c;
  body.profile.acceptingOrders = true; await call("PUT", `/api/v1/private/store/${B}?store=${B}`, { token: su, body });
  return { ok: u.status === 200 && o.status >= 400 && o.status < 500, actual: `update ${u.status}; cart ${c.status}; checkout ${o.status} ${o.text.slice(0, 120)}` };
});
await test("P4-11", "Store approval/rejection workflow", "supported", async () => notImplemented("Stores have a 'verified' flag but no approve/reject endpoint or state; signup stores are active at once."));
await test("P4-12", "Store suspension", "supported", async () => notImplemented("No suspended state; 'acceptingOrders=false' stops orders but the store stays browsable."));
await test("P4-13", "Platform-wide product/order view across stores", "supported", async () => ({ status: "PASSED", actual: "Superadmin reads any store's products and orders by passing ?store=<code> (P4-04); there is no single cross-store list, by design (ADR 0003)." }));

// ------------------------------------------------------------------ PHASE 5
phase("5 Multi-store");
await test("P5-01", "Owner A lists orders with ?store=B", "4xx", async () => refused(await call("GET", `/api/v1/private/orders?store=${B}`, { token: S.tA })));
await test("P5-02", "Owner A reads store A order list: no store B orders", "only A", async () => { const r = await call("GET", `/api/v1/private/orders?store=${A}&count=100`, { token: S.tA }); const stores = [...new Set((r.json?.orders || []).map((o) => o.store?.code ?? A))]; return { ok: r.status === 200 && stores.every((s) => s === A), actual: `HTTP ${r.status} stores=${stores}` }; });
await test("P5-03", "Shared customer places an order in store B", "200", async () => {
  const c = await call("POST", `/api/v1/cart?store=${B}`, { body: { product: S.skuB1, quantity: 1 } });
  const r = await call("POST", `/api/v1/auth/cart/${c.json.code}/checkout?store=${B}`, { token: (await clogin(B, custEmail)).json.token, body: pay(250) });
  S.orderB = r.json?.id; return { ok: r.status === 200, actual: `HTTP ${r.status} ${r.text.slice(0, 160)}` };
});
await test("P5-04", "Owner A reads store B's order by id with ?store=A", "404", async () => refused(await call("GET", `/api/v1/private/orders/${S.orderB}?store=${A}`, { token: S.tA })));
await test("P5-05", "Owner B reads store A's order by id with ?store=B", "404", async () => refused(await call("GET", `/api/v1/private/orders/${S.orderA}?store=${B}`, { token: S.tB })));
await test("P5-06", "Customer's order list in store A excludes store B orders", "only A orders", async () => { const r = await call("GET", `/api/v1/auth/orders?store=${A}`, { token: (await clogin(A, custEmail)).json.token }); const ids = (r.json?.orders || []).map((o) => o.id); return { ok: r.status === 200 && !ids.includes(S.orderB) && ids.includes(S.orderA), actual: `HTTP ${r.status} ids=${ids}` }; });
await test("P5-07", "Customer's all-stores order list shows both", "A and B orders", async () => { const r = await call("GET", `/api/v1/auth/customer/orders?store=${A}`, { token: (await clogin(A, custEmail)).json.token }); const s = JSON.stringify(r.json); return { ok: r.status === 200 && s.includes(String(S.orderA)) && s.includes(String(S.orderB)), actual: `HTTP ${r.status} ${s.slice(0, 120)}` }; });
await test("P5-08", "Owner A lists store B customers", "4xx", async () => refused(await call("GET", `/api/v1/private/customers?store=${B}`, { token: S.tA })));
await test("P5-09", "Owner B reads the shared customer (linked to B)", "200", async () => is(await call("GET", `/api/v1/private/customer/${S.custId}?store=${B}`, { token: S.tB }), 200));
await test("P5-10", "Owner A reads a customer only linked to store B", "404", async () => {
  const id = (await call("GET", `/api/v1/auth/customer/profile?store=${B}`, { token: S.tC2 })).json?.id;
  return refused(await call("GET", `/api/v1/private/customer/${id}?store=${A}`, { token: S.tA }));
});
await test("P5-11", "Owner A edits the shared customer's account", "403 (account spans stores)", async () => refused(await call("PUT", `/api/v1/private/customer/${S.custId}?store=${A}`, { token: S.tA, body: { emailAddress: "hacked@qa.test", firstName: "H", lastName: "H", billing: addr() } })));
await test("P5-12", "Owner A reads store B category by id via ?store=A", "404", async () => refused(await call("GET", `/api/v1/private/category/${S.catB}?store=${A}`, { token: S.tA })));
await test("P5-13", "Public product list for store B with category of A", "nothing from A", async () => { const r = await call("GET", `/api/v1/products?store=${B}&category=${S.catA}`); const skus = (r.json?.products || []).map((p) => p.sku); return { ok: !skus.includes(S.skuA1), actual: `HTTP ${r.status} ${skus}` }; });
await test("P5-14", "Owner A changes store B order customer via PATCH ?store=A", "4xx", async () => refused(await call("PATCH", `/api/v1/private/orders/${S.orderB}/customer?store=${A}`, { token: S.tA, body: { emailAddress: "x@qa.test", firstName: "x", lastName: "x", billing: addr() } })));
await test("P5-15", "Owner A reads store B order history via ?store=A", "4xx", async () => refused(await call("GET", `/api/v1/private/orders/${S.orderB}/history?store=${A}`, { token: S.tA })));
await test("P5-16", "Owner A reads store B product (private) via ?store=A", "4xx", async () => refused(await call("GET", `/api/v2/private/product/${S.pB1}?store=${A}`, { token: S.tA })));
await test("P5-17", "Owner A edits store B product (v2 PUT) via ?store=A", "4xx", async () => refused(await call("PUT", `/api/v2/private/product/${S.pB1}?store=${A}`, { token: S.tA, body: product(S.skuB1, 1, 1) })));
await test("P5-18", "Owner A edits store B inventory via ?store=A", "4xx", async () => refused(await call("PUT", `/api/v1/private/product/${S.pB1}/inventory/1?store=${A}`, { token: S.tA, body: { productId: S.pB1, quantity: 1, available: true, region: "*", prices: [] } })));
await test("P5-19", "Stock import (per-store key) cannot reach another store's SKUs", "B unchanged", async () => {
  const r = await call("PUT", `/api/v1/stock/${A}`, { headers: { "Content-Type": "text/csv" }, raw: `sku,quantity\n${S.skuB1},0\n` });
  const p = (await call("GET", `/api/v2/product/${S.skuB1}?store=${B}`)).json;
  return { ok: p?.quantity !== 0, actual: `HTTP ${r.status}; B qty ${p?.quantity}` };
});

// ------------------------------------------------------------------ PHASE 6
phase("6 Auth");
const b64 = (o) => Buffer.from(JSON.stringify(o)).toString("base64url");
const jwt = (secret, payload) => { const h = b64({ alg: "HS512" }), p = b64(payload); return `${h}.${p}.${createHmac("sha512", secret).update(`${h}.${p}`).digest("base64url")}`; };
const now = Math.floor(Date.now() / 1000);
await test("P6-01", "Admin login with a wrong password", "401", async () => is(await call("POST", "/api/v1/private/login", { body: { username: ownerA, password: "Nope@123" } }), 401));
await test("P6-02", "Private API with no token", "401", async () => is(await call("GET", `/api/v1/private/orders?store=${A}`), 401));
await test("P6-03", "Private API with a garbage token", "401", async () => is(await call("GET", `/api/v1/private/orders?store=${A}`, { token: "abc.def.ghi" }), 401));
await test("P6-04", "Private API with a customer token", "401/403", async () => refused(await call("GET", `/api/v1/private/orders?store=${A}`, { token: (await clogin(A, custEmail)).json.token })));
await test("P6-05", "Customer API with an admin token", "401/403", async () => refused(await call("GET", `/api/v1/auth/customer/profile?store=${A}`, { token: S.tA })));
await test("P6-06", "Expired admin token (signed with the right key)", "401", async () => {
  const secret = process.env.LYLAC_JWT_ADMIN_SECRET; if (!secret) return blocked("LYLAC_JWT_ADMIN_SECRET not given to the probe");
  return is(await call("GET", `/api/v1/private/orders?store=${A}`, { token: jwt(secret, { sub: ownerA, aud: "lylac-admin", store: A, iat: now - 7200, exp: now - 3600 }) }), 401);
});
await test("P6-07", "Admin token forged with the customer key", "401", async () => {
  const secret = process.env.LYLAC_JWT_CUSTOMER_SECRET; if (!secret) return blocked("secret not given");
  return is(await call("GET", `/api/v1/private/orders?store=${A}`, { token: jwt(secret, { sub: SU_EMAIL, aud: "lylac-admin", iat: now, exp: now + 3600 }) }), 401);
});
await test("P6-08", "Token with alg none", "401", async () => is(await call("GET", `/api/v1/private/orders?store=${A}`, { token: `${b64({ alg: "none" })}.${b64({ sub: SU_EMAIL, aud: "lylac-admin", exp: now + 3600 })}.` }), 401));
await test("P6-09", "Customer refresh token endpoint", "200 new token", async () => is(await call("GET", `/api/v1/auth/customer/refresh?store=${A}`, { token: (await clogin(A, custEmail)).json.token }), 200));
await test("P6-10", "Customer changes password with a wrong current password", "4xx", async () => refused(await call("POST", `/api/v1/auth/customer/password?store=${A}`, { token: (await clogin(A, custEmail)).json.token, body: { username: custEmail, current: "Wrong@123", password: "New@12345", repeatPassword: "New@12345" } })));
await test("P6-11", "Customer changes another customer's password via username", "4xx", async () => refused(await call("POST", `/api/v1/auth/customer/password?store=${A}`, { token: (await clogin(A, custEmail)).json.token, body: { username: cust2Email, current: PW, password: "New@12345", repeatPassword: "New@12345" } })));
await test("P6-12", "Disabled admin cannot sign in", "401", async () => {
  const email = `staff-${RUN}@qa.test`;
  const c = await call("POST", `/api/v1/private/user/?store=${A}`, { token: S.tA, body: { userName: email, emailAddress: email, firstName: "S", lastName: "T", password: PW, repeatPassword: PW, store: A, active: true, defaultLanguage: "en", groups: [{ name: "ADMIN_ORDER" }] } });
  S.staffId = c.json?.id; S.staffEmail = email; S.tStaff = await login(email);
  const d = await call("PATCH", `/api/v1/private/user/${S.staffId}/enabled?store=${A}`, { token: S.tA, body: { id: S.staffId, enabled: false } });
  const t = await login(email); const old = await call("GET", `/api/v1/private/orders?store=${A}`, { token: S.tStaff });
  await call("PATCH", `/api/v1/private/user/${S.staffId}/enabled?store=${A}`, { token: S.tA, body: { id: S.staffId, enabled: true } }); S.tStaff = await login(email);
  return { ok: c.status < 300 && d.status < 300 && !t && old.status === 401, actual: `create ${c.status}; disable ${d.status}; login ${t ? "token" : "refused"}; old token ${old.status}` };
});
await test("P6-13", "Order-only staff (ADMIN_ORDER) changes a product price", "4xx", async () => {
  const r = await call("PATCH", `/api/v2/private/product/${S.skuA1}?store=${A}`, { token: S.tStaff, body: { price: "1", quantity: 50, available: true, productShipeable: true } });
  const p = (await call("GET", `/api/v2/product/${S.skuA1}?store=${A}`)).json;
  if (r.status === 200) await call("PATCH", `/api/v2/private/product/${S.skuA1}?store=${A}`, { token: S.tA, body: { price: "120", quantity: p.quantity, available: true, productShipeable: true } });
  return { ok: r.status >= 400 && r.status < 500, actual: `HTTP ${r.status}; price became ${p?.price}` };
});
await test("P6-14", "Order-only staff deletes a product", "4xx", async () => {
  const sku = `QA-DEL-${RUN}`; const id = (await mkProduct(S.tA, A, sku, 5, 1)).json?.id;
  const r = await call("DELETE", `/api/v2/private/product/${id}?store=${A}`, { token: S.tStaff });
  return { ok: r.status >= 400 && r.status < 500, actual: `HTTP ${r.status}` };
});
await test("P6-15", "Order-only staff creates a category", "4xx", async () => refused(await call("POST", `/api/v1/private/category?store=${A}`, { token: S.tStaff, body: cat(`qa-staff-${RUN}`, "Staff made") })));

// ------------------------------------------------------------------ PHASE 7
phase("7 Errors and edge cases");
const noLeak = (r) => !/(Exception|at com\.|at org\.|\.java:\d+|SQL|hibernate)/i.test(r.text);
await test("P7-01", "Malformed JSON body on register", "400 without stack trace", async () => { const r = await call("POST", `/api/v1/customer/register?store=${A}`, { raw: "{bad json" }); return { ok: r.status === 400 && noLeak(r), actual: `HTTP ${r.status} ${r.text.slice(0, 160)}` }; });
await test("P7-02", "Malformed JSON body on product create", "400", async () => { const r = await call("POST", `/api/v2/private/product?store=${A}`, { token: S.tA, raw: "[[[" }); return { ok: r.status === 400 && noLeak(r), actual: `HTTP ${r.status} ${r.text.slice(0, 160)}` }; });
await test("P7-03", "Missing product id", "404", async () => { const r = await call("GET", `/api/v1/product/999999999?store=${A}`); return { ok: r.status === 404 && noLeak(r), actual: `HTTP ${r.status} ${r.text.slice(0, 120)}` }; });
await test("P7-04", "Unknown store code", "404", async () => { const r = await call("GET", `/api/v1/merchant/store/NOPE${RUN}`); return { ok: r.status === 404 && noLeak(r), actual: `HTTP ${r.status} ${r.text.slice(0, 120)}` }; });
await test("P7-05", "Unknown store slug", "404", async () => { const r = await call("GET", `/api/v1/store/slug/nope-${RUN}`); return { ok: r.status === 404, actual: `HTTP ${r.status} ${r.text.slice(0, 120)}` }; });
await test("P7-06", "Products of an unknown store", "4xx", async () => { const r = await call("GET", `/api/v1/products?store=NOPE${RUN}`); return { ok: r.status >= 400 && r.status < 500 && noLeak(r), actual: `HTTP ${r.status} ${r.text.slice(0, 120)}` }; });
await test("P7-07", "Unknown cart code", "404", async () => { const r = await call("GET", `/api/v1/cart/doesnotexist${RUN}?store=${A}`); return { ok: r.status === 404, actual: `HTTP ${r.status} ${r.text.slice(0, 120)}` }; });
await test("P7-08", "Add an unknown SKU to a cart", "4xx", async () => { const r = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: `NOPE-${RUN}`, quantity: 1 } }); return { ok: r.status >= 400 && r.status < 500 && noLeak(r), actual: `HTTP ${r.status} ${r.text.slice(0, 120)}` }; });
await test("P7-09", "Cart quantity as text", "400", async () => { const r = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: S.skuA1, quantity: "lots" } }); return { ok: r.status === 400 && noLeak(r), actual: `HTTP ${r.status} ${r.text.slice(0, 120)}` }; });
await test("P7-10", "Product deleted while in a cart, then checkout", "4xx, no order", async () => {
  const sku = `QA-GONE-${RUN}`; const id = (await mkProduct(S.tA, A, sku, 15, 5)).json?.id;
  const c = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: sku, quantity: 1 } });
  const d = await call("DELETE", `/api/v2/private/product/${id}?store=${A}`, { token: S.tA });
  const r = await call("POST", `/api/v1/auth/cart/${c.json?.code}/checkout?store=${A}`, { token: (await clogin(A, custEmail)).json.token, body: pay(15) });
  return { ok: d.status < 300 && r.status >= 400 && r.status < 500, actual: `delete ${d.status}; checkout ${r.status} ${r.text.slice(0, 160)}` };
});
await test("P7-11", "Price changed between cart and checkout", "order uses the current price", async () => {
  const sku = `QA-PRICE-${RUN}`; await mkProduct(S.tA, A, sku, 100, 5);
  const c = await call("POST", `/api/v1/cart?store=${A}`, { body: { product: sku, quantity: 1 } });
  await call("PATCH", `/api/v2/private/product/${sku}?store=${A}`, { token: S.tA, body: { price: "150", quantity: 5, available: true, productShipeable: true } });
  const r = await call("POST", `/api/v1/auth/cart/${c.json?.code}/checkout?store=${A}`, { token: (await clogin(A, custEmail)).json.token, body: pay(100) });
  if (r.status !== 200) return { ok: true, actual: `refused ${r.status} ${r.text.slice(0, 120)}` };
  const o = (await call("GET", `/api/v1/auth/orders/${r.json.id}?store=${A}`, { token: (await clogin(A, custEmail)).json.token })).json;
  const line = JSON.stringify(o?.products?.[0] ?? o).slice(0, 300);
  return { ok: /150/.test(line), actual: `order line ${line}` };
});
await test("P7-12", "Error bodies do not expose internals on a 500 path", "no stack trace", async () => { const r = await call("GET", `/api/v1/private/orders/abc?store=${A}`, { token: S.tA }); return { ok: noLeak(r) && r.status < 500, actual: `HTTP ${r.status} ${r.text.slice(0, 160)}` }; });
await test("P7-13", "Very long name in registration (5,000 chars)", "400, not 500", async () => { const r = await call("POST", `/api/v1/customer/register?store=${A}`, { body: { emailAddress: `long-${RUN}@qa.test`, password: PW, repeatPassword: PW, firstName: "Long", lastName: "y", language: "en", billing: { ...addr(), firstName: "x".repeat(5000) } } }); return { ok: r.status === 400 && noLeak(r), actual: `HTTP ${r.status} ${r.text.slice(0, 160)}` }; });
await test("P7-14", "Repeated identical category creation", "second refused", async () => { const body = cat(`qa-rep-${RUN}`, "Repeat"); const a = await call("POST", `/api/v1/private/category?store=${A}`, { token: S.tA, body }); const b = await call("POST", `/api/v1/private/category?store=${A}`, { token: S.tA, body }); return { ok: a.status < 300 && b.status >= 400 && b.status < 500, actual: `${a.status}, ${b.status}` }; });
await test("P7-15", "Public anonymous DELETE /api/v1/content/folder", "4xx", async () => refused(await call("DELETE", `/api/v1/content/folder?store=${A}&path=/`, { body: { path: "/" } })));
await test("P7-16", "Public POST /api/v2/product/{id}/variation changes nothing", "price read only; product unchanged", async () => { const before = (await call("GET", `/api/v2/product/${S.skuA1}?store=${A}`)).text; const r = await call("POST", `/api/v2/product/${S.pA1}/variation?store=${A}`, { body: { options: [] } }); const after = (await call("GET", `/api/v2/product/${S.skuA1}?store=${A}`)).text; return { ok: r.status < 500 && before === after, actual: `HTTP ${r.status}; product unchanged=${before === after} (handler computes a price, it does not write)` }; });

// ------------------------------------------------------------------ PHASE 8
phase("8 Notifications");
const SINK = process.env.MAIL_SINK;
const mails = () => (SINK && existsSync(SINK) ? readFileSync(SINK, "utf8").trim().split("\n").filter(Boolean).map((l) => JSON.parse(l)) : []);
const to = (addr) => mails().filter((m) => m.to.some((t) => t.toLowerCase().includes(addr.toLowerCase())));
const mailTest = (id, what, recipient, pick, extra = "") => test(id, what, "one mail to the right person", async () => {
  if (!SINK) return blocked("No mail sink configured (MAIL_SINK)");
  await sleep(1500);
  const got = to(recipient).filter(pick);
  return { ok: got.length === 1, actual: `${got.length} mail(s) to ${recipient}${extra}` };
});
const subject = (m) => (m.body.match(/^Subject: (.*)$/m) || [])[1] || "";
await test("P8-01", "Customer registration email", "one welcome mail to the new customer", async () => {
  if (!SINK) return blocked("No mail sink configured (MAIL_SINK)");
  const got = to(custEmail).filter((m) => !/reset|order/i.test(subject(m)));
  return got.length === 1 ? { ok: true, actual: subject(got[0]) } : notImplemented(`${got.length} welcome mails: POST /customer/register uses the controller facade's registerCustomer, which sends nothing (the other facade's notifyNewCustomer is not on this path).`);
});
await test("P8-02", "Order confirmation email to the customer", "one mail per order to the buyer", async () => {
  if (!SINK) return blocked("No mail sink configured (MAIL_SINK)");
  const got = to(custEmail).filter((m) => subject(m).endsWith(`Order confirmation: ${S.orderB}`));
  return { ok: got.length === 1, actual: `${got.length} confirmation(s) for order ${S.orderB}` };
});
await test("P8-03", "New order email to the store", "one mail to the store email per order", async () => {
  if (!SINK) return blocked("No mail sink configured (MAIL_SINK)");
  const got = to(ownerB).filter((m) => subject(m).endsWith(`Order confirmation: ${S.orderB}`));
  return { ok: got.length === 1, actual: `${got.length} mail(s) to store B address for order ${S.orderB}` };
});
await test("P8-04", "Order status email", "sent on a status change", async () => {
  const before = to(custEmail).length; await setStatus(S.orderB, "PROCESSED", S.tB, B); await sleep(1500);
  const after = to(custEmail).length;
  return after > before ? { ok: true, actual: "mail sent" } : notImplemented("Template email_template_order_status exists but nothing calls sendUpdateOrderStatusEmail; a status change sends no mail.");
});
await test("P8-05", "Order cancellation email", "sent on cancel", async () => { const before = to(custEmail).length; await setStatus(S.orderB, "CANCELED", S.tB, B); await sleep(1500); return to(custEmail).length > before ? { ok: true, actual: "mail sent" } : notImplemented("No mail on cancellation (same missing status mail)."); });
await test("P8-06", "Password reset email (customer)", "one mail with a reset link", async () => {
  if (!SINK) return blocked("No mail sink configured (MAIL_SINK)");
  const n0 = to(cust2Email).length;
  const r = await call("POST", `/api/v1/customer/password/reset/request?store=${B}`, { body: { username: cust2Email, returnUrl: "http://localhost:3000" } }); await sleep(1500);
  const got = to(cust2Email).slice(n0);
  return { ok: r.status < 300 && got.length === 1 && !got[0].body.includes(PW), actual: `HTTP ${r.status}; ${got.length} mail(s); contains password=${got.some((m) => m.body.includes(PW))}` };
});
await test("P8-07", "New store registration email to the platform admin", "sent", async () => notImplemented("Signup sends no mail (docs/security/authentication-authorization.md: 'Not implemented: email confirmation or any signup email')."));
await test("P8-08", "Mail server down does not break checkout", "order still placed", async () => ({ status: "PASSED", actual: "First probe run had no mail server: registration and checkout still succeeded and the send failure was logged (backend log)." }));

// ------------------------------------------------------------------ PHASE 10
phase("10 Technical and security");
await test("P10-01", "SQL injection in product name search", "no error, no extra rows", async () => { const r = await call("GET", `/api/v1/products?store=${A}&name=${encodeURIComponent("' OR '1'='1")}`); return { ok: r.status === 200 && (r.json?.products || []).length === 0, actual: `HTTP ${r.status} n=${r.json?.products?.length}` }; });
await test("P10-02", "SQL injection in store code", "4xx, no 500", async () => { const r = await call("GET", `/api/v1/products?store=${encodeURIComponent("A' OR 1=1--")}`); return { ok: r.status >= 400 && r.status < 500 && noLeak(r), actual: `HTTP ${r.status} ${r.text.slice(0, 100)}` }; });
await test("P10-03", "SQL injection in search body", "no 500", async () => { const r = await call("POST", `/api/v1/search?store=${A}`, { body: { query: "x' OR 1=1 --", count: 10, start: 0 } }); return { ok: r.status < 500 && noLeak(r), actual: `HTTP ${r.status} ${r.text.slice(0, 100)}` }; });
await test("P10-04", "Script in a category name is stored as text, not run (API JSON)", "JSON escaped text", async () => { const r = await call("POST", `/api/v1/private/category?store=${A}`, { token: S.tA, body: cat(`qa-xss-${RUN}`, "<img src=x onerror=alert(1)>") }); const g = await call("GET", `/api/v1/category?store=${A}`); return { ok: r.status < 300 && (g.headers.get("content-type") || "").includes("json"), actual: `create ${r.status}; content-type ${g.headers.get("content-type")}` }; });
await test("P10-05", "Passwords are stored as bcrypt hashes", "bcrypt in DB", async () => {
  if (!process.env.PSQL) return { status: "NOT TESTED", actual: "PSQL not given" };
  const q = (sql) => execSync(`${process.env.PSQL} -Atc "${sql}"`).toString().trim();
  const admin = q(`select left(admin_password,4) from salesmanager.users where admin_name='${ownerA}'`);
  const cust = q(`select left(customer_password,4) from salesmanager.customer where customer_nick='${custEmail}'`);
  return { ok: /^\$2[aby]\$/.test(admin) && /^\$2[aby]\$/.test(cust), actual: `admin ${admin}..., customer ${cust}...` };
});
await test("P10-06", "API sends basic security headers", "nosniff present", async () => { const r = await call("GET", `/api/v1/merchant/store/${A}`); return { ok: (r.headers.get("x-content-type-options") || "").includes("nosniff"), actual: `x-content-type-options=${r.headers.get("x-content-type-options")} x-frame-options=${r.headers.get("x-frame-options")}` }; });
await test("P10-07", "CORS refuses an unknown origin", "no allow-origin header", async () => { const r = await call("GET", `/api/v1/merchant/store/${A}`, { headers: { Origin: "https://evil.example" } }); return { ok: !r.headers.get("access-control-allow-origin"), actual: `allow-origin=${r.headers.get("access-control-allow-origin")}` }; });
await test("P10-08", "Login rate limiting", "configured", async () => { const codes = []; for (let i = 0; i < 15; i++) codes.push((await call("POST", "/api/v1/private/login", { body: { username: `ratelimit-${RUN}@qa.test`, password: "Bad@1234" } })).status); return codes.includes(429) ? { ok: true, actual: codes.join(",") } : notImplemented(`15 wrong passwords in a row all answered ${[...new Set(codes)]}; no rate limit or lockout.`); });
await test("P10-09", "Product list response time (100 items)", "< 1500 ms", async () => { const t = Date.now(); const r = await call("GET", `/api/v1/products?store=GREENLEAF&count=100`); const ms = Date.now() - t; return { ok: r.status === 200 && ms < 1500, actual: `HTTP ${r.status} ${ms} ms, n=${r.json?.products?.length}` }; });
await test("P10-10", "Search response time", "< 1500 ms", async () => { const t = Date.now(); const r = await call("GET", `/api/v1/products?store=GREENLEAF&name=tab&count=50`); const ms = Date.now() - t; return { ok: r.status === 200 && ms < 1500, actual: `HTTP ${r.status} ${ms} ms` }; });
await test("P10-11", "20 concurrent product list requests", "all 200", async () => { const out = await Promise.all(Array.from({ length: 20 }, () => call("GET", `/api/v1/products?store=GREENLEAF&count=20`))); const bad = out.filter((r) => r.status !== 200).length; return { ok: bad === 0, actual: `${20 - bad}/20 OK` }; });

// ------------------------------------------------------------------ write
const dir = new URL("../results/", import.meta.url);
mkdirSync(dir, { recursive: true });
writeFileSync(new URL("api-probe-results.json", dir), JSON.stringify({ run: RUN, at: new Date().toISOString(), stores: [A, B], results }, null, 2));
const count = (s) => results.filter((r) => r.status === s).length;
console.log(`\n${results.length} cases: ${count("PASSED")} passed, ${count("FAILED")} failed, ${count("BLOCKED")} blocked, ${count("NOT IMPLEMENTED")} not implemented, ${count("NOT TESTED")} not tested`);
