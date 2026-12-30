// Takes the v2 ERP screenshots from a running local stack: backend on :8080 with the demo data from seed.mjs,
// admin on :4200 (`npm start` in Lylac-one-admin-web), storefront on :3000 (`npm run dev` in Lylac-One_Frontend).
//
//   cd Lylac-One_Frontend && npx playwright install chromium
//   node ../QA/v2-demo/screenshots.mjs <owner e-mail> [password] [out-dir]
//
// Uses the storefront's own @playwright/test. Pictures go to QA/v2-demo/screenshots/ unless an out-dir is given.
import { createRequire } from 'node:module';
import { mkdirSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const require = createRequire(path.join(here, '../../Lylac-One_Frontend/package.json'));
const { chromium } = require('@playwright/test');

const [owner, password = 'Secret12', outArg] = process.argv.slice(2);
if (!owner) {
  console.error('usage: node screenshots.mjs <owner e-mail> [password] [out-dir]');
  process.exit(1);
}
const out = outArg || path.join(here, 'screenshots');
mkdirSync(out, { recursive: true });
const ADMIN = process.env.ADMIN_URL || 'http://localhost:4200';
const STORE = process.env.STORE_URL || 'http://localhost:3000';

const screens = [
  ['01-erp-dashboard', '/#/pages/erp/dashboard'],
  ['02-products', '/#/pages/erp/products'],
  ['03-stock-batches', '/#/pages/erp/inventory'],
  ['04-stock-counts', '/#/pages/erp/counts'],
  ['05-purchasing', '/#/pages/erp/purchasing'],
  ['06-sales-counter', '/#/pages/erp/sales'],
  ['07-payments-cash-expenses', '/#/pages/erp/money'],
  ['08-accounting', '/#/pages/erp/accounting'],
  ['09-gst', '/#/pages/erp/gst'],
  ['10-reports', '/#/pages/erp/reports'],
  ['11-documents', '/#/pages/erp/documents'],
  ['12-data-import', '/#/pages/erp/imports'],
  ['13-employees', '/#/pages/erp/employees'],
  ['14-settings', '/#/pages/erp/settings'],
  ['15-audit-trail', '/#/pages/erp/audit'],
];

const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
await page.goto(ADMIN + '/#/auth');
await page.fill('input[formcontrolname="username"]', owner);
await page.fill('input[formcontrolname="password"]', password);
await page.click('button[type="submit"]');
await page.waitForURL(/pages/, { timeout: 30000 });
for (const [name, route] of screens) {
  await page.goto(ADMIN + route);
  await page.waitForLoadState('networkidle');
  await page.waitForTimeout(800);
  await page.screenshot({ path: path.join(out, name + '.png'), fullPage: true });
  console.log('saved', name);
}
// the platform side, as the platform admin
await page.goto(ADMIN + '/#/auth');
await page.evaluate(() => localStorage.clear());
await page.goto(ADMIN + '/#/auth');
// LYLAC_ADMIN_EMAIL=admin@shopizer.com for a database made before the rebrand
await page.fill('input[formcontrolname="username"]', process.env.LYLAC_ADMIN_EMAIL || 'admin@lylac-one.com');
await page.fill('input[formcontrolname="password"]', 'password');
await page.click('button[type="submit"]');
await page.waitForURL(/pages/, { timeout: 30000 });
await page.goto(ADMIN + '/#/pages/erp/platform');
await page.waitForLoadState('networkidle');
await page.screenshot({ path: path.join(out, '16-platform-books.png'), fullPage: true });
// the storefront home, unchanged by v2
const shop = await browser.newPage({ viewport: { width: 1440, height: 900 } });
await shop.goto(STORE);
await shop.waitForLoadState('networkidle');
await shop.screenshot({ path: path.join(out, '17-storefront-home.png'), fullPage: true });
await browser.close();
console.log('done:', out);
