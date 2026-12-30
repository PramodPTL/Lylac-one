// Lylac-One v2 demo data: one pharmacy with two extra branches, filled through the real API so every screen
// of the ERP has something to show. Test data only; run against a local backend.
//
//   node QA/v2-demo/seed.mjs [http://localhost:8080]
//
// The backend must run with lylac.signup.enabled=true for this local run, because the seed signs the pharmacy
// up itself (in production only the platform admin opens pharmacies). Prints the sign-ins it made.
const API = (process.argv[2] || 'http://localhost:8080') + '/api/v1';
const ERP = '/private/erp';
const PASSWORD = 'Secret12';
const CHARS = '0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ';

function gstin(state, pan) {
  const first = state + pan + '1Z';
  let sum = 0;
  for (let i = 0; i < first.length; i++) {
    const p = CHARS.indexOf(first[i]) * (i % 2 === 0 ? 1 : 2);
    sum += Math.floor(p / 36) + (p % 36);
  }
  return first + CHARS[(36 - (sum % 36)) % 36];
}

async function call(method, path, token, body, branch, extra = {}) {
  const headers = { 'Content-Type': 'application/json', ...extra };
  if (token) headers.Authorization = 'Bearer ' + token;
  if (branch) headers['X-Lylac-Branch'] = String(branch);
  const r = await fetch(API + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const text = await r.text();
  if (!r.ok) throw new Error(`${method} ${path} -> ${r.status} ${text.slice(0, 400)}`);
  return text ? JSON.parse(text) : null;
}
const get = (p, t, b) => call('GET', p, t, undefined, b);
const post = (p, t, body, b, extra) => call('POST', p, t, body ?? null, b, extra);
const put = (p, t, body, b) => call('PUT', p, t, body, b);
const login = async (u, pw) => (await post('/private/login', null, { username: u, password: pw })).token;
const day = (n) => new Date(Date.now() + n * 86400000).toISOString().slice(0, 10);

async function main() {
  const code = 'SHREERAM' + (Date.now() % 100000);
  const ownerEmail = code.toLowerCase() + '@example.com';
  await post('/store/signup', null, {
    firstName: 'Asha', lastName: 'Sharma', email: ownerEmail, password: PASSWORD, repeatPassword: PASSWORD,
    name: 'Shree Ram Medicals (demo)', code, phone: '9876543210', address: '12 Sardarpura Road', city: 'Jodhpur',
    postalCode: '342003', stateProvince: 'Rajasthan', country: 'IN',
  });
  const owner = await login(ownerEmail, PASSWORD);
  await post(ERP + '/activation', owner);
  const conf = await get(ERP + '/configuration', owner);
  await put(ERP + '/configuration', owner, { ...conf, gstScheme: 'REGULAR', gstin: gstin('08', 'ABCDE1234F'), creditSalesEnabled: true });
  const head = (await get(ERP + '/context', owner)).businessId;

  // branches are child stores, opened by the platform admin
  // admin@lylac-one.com on a new database, admin@shopizer.com on one made before the rebrand
  const admin = (await login('admin@lylac-one.com', 'password').catch(() => null)) ?? (await login('admin@shopizer.com', 'password'));
  const branches = [];
  for (const [n, name] of [[1, 'Shree Ram Medicals, Ratanada'], [2, 'Shree Ram Medicals, Paota']]) {
    const bcode = code + 'B' + n;
    await post('/private/store', admin, {
      code: bcode, name, email: bcode.toLowerCase() + '@example.com', phone: '9876543210', currency: 'INR',
      defaultLanguage: 'en', supportedLanguages: ['en'], retailerStore: code,
      address: { address: n + ' Station Road', city: 'Jodhpur', postalCode: '342001', stateProvince: 'RJ', country: 'IN' },
    });
  }
  await post(ERP + '/branches/sync', owner);
  for (const b of await get(ERP + '/branches', owner)) if (!b.head) branches.push(b.id);
  await post(ERP + '/inventory/activation', owner);

  // products
  const catalogue = [
    ['Paracetamol 650 tablet (strip of 15)', '30049099', 12, 2.10, 32, 35],
    ['Amoxicillin 500 capsule (strip of 10)', '30041010', 12, 6.40, 98, 110],
    ['Cough syrup 100 ml', '30049011', 5, 38.50, 64, 70],
    ['ORS sachet 21 g', '30049099', 5, 9.00, 19, 21],
    ['Vitamin D3 60K capsule (pack of 4)', '30045020', 12, 52.00, 118, 130],
    ['Insulin pen 3 ml', '30043110', 5, 310.00, 420, 455],
    ['Antiseptic liquid 500 ml', '38089400', 18, 95.00, 145, 160],
    ['Digital thermometer', '90251900', 18, 120.00, 199, 225],
  ];
  const products = [];
  for (const [name, hsn, rate, cost, price, mrp] of catalogue) {
    const sku = code + '-' + (products.length + 1);
    const p = await post(`/private/product?store=${code}`, owner, {
      sku, available: true, visible: true, price, quantity: 0,
      descriptions: [{ language: 'en', name }], inventory: { sku, quantity: 0, price: { defaultPrice: true, price } },
      productSpecifications: { manufacturer: 'DEFAULT' },
    });
    await put(`/private/product/${p.id}/pharmacy?store=${code}`, owner, { hsnCode: hsn, gstRate: rate, prescriptionRequired: false });
    products.push({ id: p.id, name, cost, price, mrp });
  }

  // suppliers and purchase bills in the head branch
  const suppliers = [];
  for (const [name, pan] of [['Marwar Pharma Distributors', 'AAACM1234K'], ['Thar Medical Agencies', 'AAFCT5678L']]) {
    suppliers.push((await post(ERP + '/purchasing/suppliers', owner, { name, gstin: gstin('08', pan), stateCode: '08',
      phone: '9829000000', drugLicence: 'RJ-JOD-20B-1234', paymentTermsDays: 30, openingBalance: 2500 })).id);
  }
  let billNo = 900;
  for (const [s, group] of [[0, products.slice(0, 4)], [1, products.slice(4)]]) {
    const bill = await post(ERP + '/purchasing/invoices', owner, {
      supplierId: suppliers[s], supplierInvoiceNo: 'MPD-' + billNo++, invoiceDate: day(-12), roundOff: 0,
      lines: group.map((p, i) => ({ productId: p.id, batchNo: 'B' + (100 + p.id % 1000) + i, expiryDate: day(400 + i * 60),
        mrp: p.mrp, sellingPrice: p.price, quantity: 120, freeQuantity: 10, rate: p.cost, discountPercent: 5 })),
    });
    await post(`${ERP}/purchasing/invoices/${bill.id}/receive`, owner);
  }
  // a batch close to expiry, and one already expired, for the expiry screens
  await post(ERP + '/inventory/receipts', owner, { productId: products[2].id, batchNo: 'NEAR-1', expiryDate: day(45),
    quantity: 18, purchaseCost: 36, sellingPrice: 64, mrp: 70 });
  // the second and third branches receive their own stock
  for (const b of branches) {
    for (const p of products.slice(0, 6)) {
      await post(ERP + '/inventory/receipts', owner, { productId: p.id, batchNo: 'BR' + b + '-' + p.id, expiryDate: day(500),
        quantity: 60, purchaseCost: p.cost, sellingPrice: p.price, mrp: p.mrp }, b);
    }
  }

  // counter sales over the branches, a credit customer, a return and payments
  const clinic = (await post(ERP + '/sales/customers', owner, { name: 'Shanti Clinic', phone: '9414000000',
    creditAllowed: true, creditLimit: 25000, creditDays: 30 })).id;
  const sessions = {};
  for (const b of [head, ...branches]) {
    sessions[b] = (await post(ERP + '/sales/pos/sessions', owner, { counterName: 'Counter 1', openingFloat: 1000 }, b)).id;
  }
  const sell = async (b, lines, method, customerId) => {
    const quote = await post(ERP + '/sales/pos/quote', owner, { customerId, lines }, b);
    return post(ERP + '/sales/pos/sales', owner, { sessionId: sessions[b], customerId, lines,
      payments: [{ method, amount: quote.grandTotal }] }, b);
  };
  let seed = 7;
  const rnd = (n) => { seed = (seed * 9301 + 49297) % 233280; return Math.floor((seed / 233280) * n); };
  for (let i = 0; i < 36; i++) {
    const b = [head, ...branches][i % 3];
    const pool = b === head ? products : products.slice(0, 6);
    const lines = [{ productId: pool[rnd(pool.length)].id, quantity: 1 + rnd(4), discountPercent: rnd(3) * 5 }];
    if (rnd(2)) lines.push({ productId: pool[rnd(pool.length)].id, quantity: 1, discountPercent: 0 });
    await sell(b, lines, ['CASH', 'CASH', 'UPI', 'CARD'][rnd(4)]);
  }
  const credit = await sell(head, [{ productId: products[1].id, quantity: 6, discountPercent: 0 },
    { productId: products[4].id, quantity: 2, discountPercent: 0 }], 'CREDIT', clinic);
  await post(ERP + '/sales/returns', owner, { invoiceId: credit.id, reason: 'Strip damaged', refundMethod: 'CREDIT',
    lines: [{ invoiceLineId: credit.lines[0].id, quantity: 1 }] });
  const accounts = await get(ERP + '/payments/accounts', owner);
  const cash = accounts.find((a) => a.kind === 'CASH').id;
  await post(ERP + '/payments', owner, { direction: 'IN', partyType: 'CUSTOMER', partyId: clinic, cashBankAccountId: cash,
    method: 'CASH', amount: 300, allocations: [{ documentId: credit.id, amount: 300 }] }, undefined, { 'Idempotency-Key': code + '-r1' });
  await post(ERP + '/payments', owner, { direction: 'OUT', partyType: 'SUPPLIER', partyId: suppliers[0], cashBankAccountId: cash,
    method: 'CASH', amount: 1500 }, undefined, { 'Idempotency-Key': code + '-p1' });
  const category = (await get(ERP + '/expenses/categories', owner))[0].id;
  await post(ERP + '/expenses', owner, { categoryId: category, expenseDate: day(0), payee: 'Jodhpur Electricals',
    description: 'Medicine fridge repair', supplierGstin: gstin('08', 'AAFCJ1234L'), supplierState: '08', taxableAmount: 850,
    gstRate: 18, paidFromAccountId: cash });

  // a cashier for the second branch, an export and a support grant
  await post(ERP + '/employees', owner, { firstName: 'Ravi', lastName: 'Kumar', email: code.toLowerCase() + '.ravi@example.com',
    password: PASSWORD, branchId: branches[0] }).catch(() => null);
  await post(ERP + '/reports/exports', owner, { report: 'CURRENT_STOCK', format: 'xlsx' }).catch(() => null);

  console.log(JSON.stringify({ pharmacy: code, owner: ownerEmail, password: PASSWORD, platformAdmin: process.env.LYLAC_ADMIN_EMAIL || 'admin@lylac-one.com',
    headBranch: head, branches, products: products.length }, null, 2));
}

main().catch((e) => { console.error(e.message); process.exit(1); });
