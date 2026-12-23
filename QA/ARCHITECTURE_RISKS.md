# Architecture risks

Found during the QA pass on `qa/full-pass` (from main d391fa7), updated after the security fixes on `qa/security-fixes`. Each is a risk to decide on, not a defect fixed here. Ordered by impact.

## Tenant isolation
1. **No central tenant filter.** Isolation depends on every facade and repository query passing the store (tenant-isolation.md, hardening backlog item 8). The probe tried about 40 cross-store reads and writes as another store's owner, with `?store=` swapped, and with ids from the other store: all were refused (404 or 401/403). The risk is the next endpoint that forgets the check. A Hibernate filter or a repository base that always adds the store would remove the class of bug.
2. **Group checks are uneven.** Product, inventory, price and image endpoints have no explicit group check in their controllers (ProductApi, ProductApiV2, ProductInventoryApi, ProductImageApi call no `authorizeUser`). The probe's order-only staff account (ADMIN_ORDER) was still refused on price change, product delete and category create (P6-13 to P6-15 PASSED), so the refusal comes from elsewhere today; an explicit `authorizedGroup` on every catalogue write would make it visible and keep it.
3. **Owners can create stores (QA-BUG-013).** Signup gives ADMIN_RETAILER, which may create child stores. Combined with public signup, anyone can create any number of stores. Decide whether chains are in scope.

## Security
4. **Bearer tokens cannot be revoked.** Logout clears the cookie session only; a copied bearer JWT works until it expires (7 days for customers). Password change or account disable is checked on admin tokens (store claim and `active`), not on customer tokens. Shorter lifetimes, a token version on the account, or cookie-only sessions (ADR 0024) would close it.
5. **Rate limiting is partial and per instance.** Since `qa/security-fixes` (QA-BUG-018), admin and customer sign-in lock an account for 15 minutes from one address after 5 wrong passwords. The counts live in each server's memory: they reset on restart and are not shared, so several instances need a shared store (or a limit at the proxy). Behind a proxy that hides client addresses, everyone shares one address, so a stranger can lock an account for 15 minutes. Since audit GAP-10 (2026-12-23), password reset requests, signup and the contact forms are limited per address too (`PublicFormRateLimitFilter`), with the same per-instance and proxy caveats.
6. **Prescription-only medicines can be ordered (QA-BUG-015).** Regulatory risk for a pharmacy platform; ADR 0021 is still Proposed.
7. **Admin reads go through public product endpoints.** QA-BUG-011 is fixed by letting those endpoints show unpublished products only to a request with that store's admin token. Moving the admin web to private read endpoints would keep public and admin reads apart.
8. **JWT secrets must be set per environment.** On this branch they come from `LYLAC_JWT_CUSTOMER_SECRET` / `LYLAC_JWT_ADMIN_SECRET` (ADR 0015); the probe confirmed a token signed with the customer key is refused on admin routes and `alg: none` is refused.
9. **Default superadmin.** Since `qa/security-fixes` (QA-BUG-019), outside `dev` the first superadmin password must come from `LYLAC_ADMIN_INITIAL_PASSWORD`. A database created before the fix still has `password`: change it on any shared database. The user name `admin@shopizer.com` is still the same everywhere.

## Data consistency
10. **Email is sent inside the request.** `@Async` sits on private methods (OrderFacadeImpl.notify, CustomerFacadeImpl.notifyNewCustomer), so Spring never runs them asynchronously: checkout waits for the mail server. A failed send is logged and the order stands (probe run with no mail server), but a slow mail server slows checkout.
11. **Shared cart orders are not atomic** (ADR 0018): one order per pharmacy, placed one after another; if the second fails the first stands. The storefront reports each result.
12. **Case-variant duplicate accounts may already exist** in a database (QA-BUG-007 stops new ones). `docs/operations/customer-duplicates.sql` only finds exact duplicates.
13. **USERS has no platform-wide unique user name**; signup serializes with a row lock, but POST /private/user can still create a duplicate name in another store. Sign-in then picks one.

## Performance
14. Product list (100 items) and search answered in well under the 1.5 s limit on the 57-product demo store, and 20 parallel list calls all succeeded (P10-09..11). No load test beyond that; large catalogues are untested.

## Future capability dependencies
- **Prescriptions** need: a per-order prescription record, upload storage outside the web root, a pharmacist review state in the order flow (between ORDERED and PROCESSED), and checkout refusing Rx lines until approved. Depends on ADR 0021 and legal advice.
- **Expiry and batches** need batch rows under stock (PRODUCT_AVAILABILITY) and first-expiry-first-out in `stockRow`.
- **Order status notifications** need a caller for `sendUpdateOrderStatusEmail` and a real async executor (see 10).
- **Store approval / suspension** need a store status lifecycle; `StoreAvailability` already reads `status` (SUSPENDED, DELETED hide a store) but nothing writes it.
- **Online payment** (ADR 0019) and **delivery tracking** (ADR 0020) are Proposed; V1 collects payment offline.
