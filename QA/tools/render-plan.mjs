// Builds QA/MASTER_TEST_PLAN.md and QA/TEST_PROGRESS.md from the live probe results
// (QA/results/api-probe-results.json) and the cases below that are not run by the probe.
//   node QA/tools/render-plan.mjs
import { readFileSync, writeFileSync } from "node:fs";

const root = new URL("../", import.meta.url);
const probe = JSON.parse(readFileSync(new URL("results/api-probe-results.json", root)));

// Cases checked by running the existing suites, by the new regression tests, or by reading code.
const extra = [
  // Phase 0
  ["0 Baseline", "P0-01", "Backend tests (./mvnw test, JDK 25) on main d391fa7", "BUILD SUCCESS", "PASSED", "sm-core 103 run, 0 failed, 6 skipped; sm-shop 284 run, 0 failed, 6 skipped"],
  ["0 Baseline", "P0-02", "Storefront lint", "0 errors", "PASSED", "0 errors, 9 warnings (7 no-img-element, 2 set-state-in-effect)"],
  ["0 Baseline", "P0-03", "Storefront type check", "no errors", "PASSED", "tsc --noEmit clean"],
  ["0 Baseline", "P0-04", "Storefront unit tests (Vitest)", "all pass", "PASSED", "51 files, 273 tests passed"],
  ["0 Baseline", "P0-05", "Storefront production build", "builds", "PASSED", "next build OK"],
  ["0 Baseline", "P0-06", "Storefront journey tests (Playwright)", "all pass", "BLOCKED", "Browser download is blocked in this workspace; the same suite passed in CI on main d391fa7 (2026-12-19)"],
  ["0 Baseline", "P0-07", "Admin npm ci", "installs", "PASSED", "Needs npm 11 (as CI's Node 24 has); npm 10 says the lock file is out of sync"],
  ["0 Baseline", "P0-08", "Admin production build", "builds", "PASSED", "ng build OK (Sass @import deprecation warnings)"],
  ["0 Baseline", "P0-09", "Admin unit tests (Karma)", "all pass", "PASSED", "87 of 87 specs, run in Electron's Chromium (Chrome download blocked)"],
  ["0 Baseline", "P0-10", "Admin lint (ng lint)", "0 errors", "FAILED", "2,027 errors, pre-existing (quote-props 546, no-unused-vars 419, member-ordering 363...). CI does not run it. QA-BUG-016"],
  ["0 Baseline", "P0-11", "CI on main", "green", "PASSED", "Admin, Storefront and Backend checks all success on d391fa7"],
  // Phase 9: inspection only (plan: do not implement)
  ["9 Pharmacy", "P9-01", "Prescription-required product identification", "flag on product", "PASSED", "PharmacyProduct.prescriptionRequired and drugSchedule (OTC, G, H, H1, X) set from the admin product form (ADR 0021, module 8.16)"],
  ["9 Pharmacy", "P9-02", "Prescription upload", "documented", "NOT IMPLEMENTED", "ADR 0021 is Proposed; prescription handling waits on legal advice"],
  ["9 Pharmacy", "P9-03", "Prescription review / approval / rejection", "documented", "NOT IMPLEMENTED", "No review state or screen"],
  ["9 Pharmacy", "P9-04", "Prescription-required product can be ordered without a prescription", "refused", "BLOCKED", "Checkout never reads prescriptionRequired: an Rx product is ordered like any other. Needs ADR 0021 decision. QA-BUG-015"],
  ["9 Pharmacy", "P9-05", "Product expiry management", "documented", "NOT IMPLEMENTED", "No expiry or batch fields"],
  ["9 Pharmacy", "P9-06", "Stock management", "per-store stock", "PASSED", "Stock rows per product, stock import by SKU (ADR 0022), checkout takes stock and refuses oversell (P3-14, P3-15)"],
  ["9 Pharmacy", "P9-07", "Out-of-stock handling", "cannot order", "PASSED", "Checkout refuses (P3-15); storefront lists available=true only; the cart refuses more than the stock (P2-29, QA-BUG-012 fixed)"],
  ["9 Pharmacy", "P9-08", "Brand and generic identification", "documented", "NOT IMPLEMENTED", "Composition field only; no brand/generic link"],
  ["9 Pharmacy", "P9-09", "Restricted product handling (schedule X, H1)", "documented", "NOT IMPLEMENTED", "Schedule is stored and shown, not enforced"],
  // Phase 10 items covered by existing automated tests
  ["10 Technical and security", "P10-12", "File upload content check (HTML disguised as image)", "refused", "PASSED", "Live P1-36 and UploadedFileSafetyIntegrationTest"],
  ["10 Technical and security", "P10-13", "CSRF", "not applicable to bearer API; cookie session sends a CSRF token", "PASSED", "CustomerSessionCookieIntegrationTest (X-CSRF-Token with the lylac_session cookie)"],
  ["10 Technical and security", "P10-14", "Unauthenticated access to every admin/customer route", "401", "PASSED", "EndpointAuthorizationInventoryIntegrationTest walks every mapped route"],
  ["10 Technical and security", "P10-15", "Backup and recovery procedure", "documented", "NOT IMPLEMENTED", "No backup or restore runbook in docs/operations"],
  ["10 Technical and security", "P10-16", "Audit logging", "who changed what", "NOT IMPLEMENTED", "Only Shopizer's audit columns (date modified, updt_id); no audit log"],
  ["10 Technical and security", "P10-17", "Error logging and monitoring", "documented", "PASSED", "Errors logged with stack traces server-side; callers get fixed text (RestErrorHandler). Actuator health only; no external monitoring"],
];

// New regression tests (all run in sm-shop, all failed before their fix).
const regressions = [
  ["QA-BUG-001", "StoreNotTakingOrdersIntegrationTest", 1],
  ["QA-BUG-002", "ProductInputValidationIntegrationTest", 4],
  ["QA-BUG-003", "AdminLoginEmailCaseIntegrationTest", 1],
  ["QA-BUG-004", "CheckoutErrorStatusIntegrationTest", 4],
  ["QA-BUG-005/006", "CategoryInputValidationIntegrationTest", 2],
  ["QA-BUG-007/008", "CustomerRegistrationInputIntegrationTest", 3],
  ["QA-BUG-009", "PrivateProductOtherStoreIntegrationTest", 1],
  ["QA-BUG-010", "OverlongValueIntegrationTest", 1],
  ["QA-BUG-011", "UnpublishedProductVisibilityIntegrationTest", 1],
  ["QA-BUG-012", "CartStockLimitIntegrationTest", 1],
  ["QA-BUG-014", "PublicSecurityHeadersIntegrationTest", 1],
  ["QA-BUG-018", "SignInThrottleIntegrationTest (+ unit SignInThrottleTest, 2)", 5],
  ["QA-BUG-019", "unit InitialAdminPasswordTest", 4],
  ["QA-BUG-020", "unit DefaultProfileTest", 1],
];

const bugOf = { "P1-44": "QA-BUG-011 (fixed)", "P1-45": "QA-BUG-011 (fixed)", "P2-29": "QA-BUG-012 (fixed)", "P4-09": "QA-BUG-013 (BLOCKED: product decision)", "P10-06": "QA-BUG-014 (fixed)", "P10-08": "QA-BUG-018 (fixed)" };
const rows = [...probe.results.map((r) => [r.phase, r.id, r.scenario, r.expected, r.status, (bugOf[r.id] ? bugOf[r.id] + ". " : "") + r.actual]),
  ...extra];
const phases = [...new Set(rows.map((r) => r[0]))].sort((a, b) => parseInt(a) - parseInt(b));
const esc = (s) => String(s ?? "").replace(/\|/g, "\\|").replace(/\n/g, " ").slice(0, 220);
const STATUSES = ["PASSED", "FAILED", "BLOCKED", "NOT IMPLEMENTED", "NOT TESTED"];
const count = (list) => Object.fromEntries(STATUSES.map((s) => [s, list.filter((r) => r[4] === s).length]));

let plan = `# Lylac-One master test plan

**Branch:** \`qa/security-fixes\` (stacked on \`qa/full-pass\`, from \`main\` at \`d391fa7\`). **Run:** ${probe.at.slice(0, 16).replace("T", " ")} UTC, live probe run \`${probe.run}\` (test pharmacies ${probe.stores.join(" and ")}).

How each case was run:
- **P0** cases: the existing suites and builds, run in a cloud workspace.
- **P1 to P8 and P10-01..11**: \`QA/api-probe/probe.mjs\`, real HTTP calls against the backend (profile \`postgres,dev\`, 64+ byte JWT secrets shared with the probe, local PostgreSQL 16, public signup switched on for the run, mail sent to a local SMTP catcher). It creates its own pharmacies, owners and customers with a run suffix and touches no other data.
- **P9** and the rest of **P10**: reading the code and the existing automated tests (named in the result).
- Each fixed bug also has a backend regression test (see QA/BUG_TRACKER.md) that failed before the fix.

Statuses: PASSED, FAILED, BLOCKED (cannot be tested or fixed here without a decision or a tool), NOT IMPLEMENTED (the feature does not exist), NOT TESTED.
"FAILED" rows below are open defects after the fixes on this branch; each has a bug id in QA/BUG_TRACKER.md.

Order lifecycle used by this plan (it differs from the plan's draft list): \`ORDERED -> PROCESSED -> OUT_FOR_DELIVERY or READY_FOR_PICKUP -> DELIVERED -> REFUNDED\`, \`CANCELED\` from any step before DELIVERED, \`OUT_FOR_DELIVERY -> PROCESSED\` when a delivery fails (OrderStatusFlow, ADR 0020). PENDING, CONFIRMED, READY_FOR_DELIVERY and SHIPPED do not exist; there is no separate REJECTED status (rejection is CANCELED).
`;
for (const p of phases) {
  const list = rows.filter((r) => r[0] === p);
  const c = count(list);
  plan += `\n## Phase ${p}\n\n${list.length} cases: ${STATUSES.filter((s) => c[s]).map((s) => `${c[s]} ${s}`).join(", ")}.\n\n| ID | Scenario | Expected | Status | Actual |\n|---|---|---|---|---|\n`;
  for (const r of list) plan += `| ${r[1]} | ${esc(r[2])} | ${esc(r[3])} | ${r[4]} | ${esc(r[5])} |\n`;
}
plan += `\n## Regression tests added\n\n| Bug | Test class (sm-shop; integration.qa unless marked unit) | Tests |\n|---|---|---|\n` + regressions.map((r) => `| ${r[0]} | ${r[1]} | ${r[2]} |`).join("\n") + "\n";
writeFileSync(new URL("MASTER_TEST_PLAN.md", root), plan);

const all = count(rows);
let progress = `# Test progress

**Current state:** all phases 0 to 10 executed in one pass (as asked on 2026-12-22), then the security items fixed on \`qa/security-fixes\` and the probe run again; nothing is merged into main.
**Executed cases:** ${rows.length} (${all.PASSED} PASSED, ${all.FAILED} FAILED, ${all.BLOCKED} BLOCKED, ${all["NOT IMPLEMENTED"]} NOT IMPLEMENTED, ${all["NOT TESTED"]} NOT TESTED).

| Phase | Cases | Passed | Failed | Blocked | Not implemented | Not tested |
|---|---|---|---|---|---|---|
`;
for (const p of phases) { const c = count(rows.filter((r) => r[0] === p)); progress += `| ${p} | ${Object.values(c).reduce((a, b) => a + b, 0)} | ${c.PASSED} | ${c.FAILED} | ${c.BLOCKED} | ${c["NOT IMPLEMENTED"]} | ${c["NOT TESTED"]} |\n`; }
progress += `\nBugs: see QA/BUG_TRACKER.md for the fixed and open defects and their severity. Regression tests added: ${regressions.reduce((a, r) => a + r[2], 0)} tests in ${regressions.length} classes.\n`;
progress += `
## Build and test results

| Check | Baseline (main d391fa7) | qa/full-pass | qa/security-fixes |
|---|---|---|---|
| Backend sm-core tests | 103 run, 0 failed, 6 skipped | 103 run, 0 failed, 6 skipped | 103 run, 0 failed, 6 skipped |
| Backend sm-shop tests | 284 run, 0 failed, 6 skipped | 301 run, 0 failed, 6 skipped (17 new) | 314 run, 0 failed, 6 skipped (13 more) |
| Storefront lint / types / unit tests / build | 0 errors (9 warnings) / clean / 273 passed / OK | unchanged (no storefront code changed) | unchanged |
| Storefront journeys (Playwright) | BLOCKED here, green in CI | not run here | not run here |
| Admin build / unit tests | OK / 87 passed | unchanged (no admin code changed) | unchanged |
| Admin lint | 2,027 errors (QA-BUG-016) | unchanged | unchanged |
| Live API probe | 28 failed on the first run (6 of them were mistakes in the probe, corrected) | 4 failed (QA-BUG-011 to 014) | ${probe.results.filter((r) => r.status === "FAILED").length} failed (QA-BUG-013, a product decision) |
| Fresh database, no profile | not checked | not checked | starts as \`postgres\` only; refuses to start without LYLAC_ADMIN_INITIAL_PASSWORD; with it, \`password\` is refused (401) and the configured one signs in |

Two older tests were updated to the new rules, keeping what they check: \`StorefrontCatalogContractIntegrationTest\` (a hidden product: 404 for shoppers, read as not visible by its admin) and \`OfflinePaymentCheckoutIntegrationTest\` / \`ShopHistoryCheckoutIntegrationTest\` (checkout oversell: the stock now drops after the cart is filled, since the cart refuses more than the stock).
Skipped backend tests are the upstream \`@Disabled\` ones (Shopizer content, shipping and invoice tests); none were added or disabled by this pass.
Note: the backend suite must not run while a local backend is running from the same folder; both lock \`files/\` (Infinispan), and the upload tests then fail.
`;
writeFileSync(new URL("TEST_PROGRESS.md", root), progress);
console.log(`${rows.length} cases`, all);
