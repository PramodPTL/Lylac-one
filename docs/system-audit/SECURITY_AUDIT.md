# Security audit

Findings and status live in [ISSUES_LOG.md](ISSUES_LOG.md) (SEC-01 to SEC-12, BE-*).

## Root causes
1. Imperative authorization: a check missing in one handler leaves it open.
2. Request DTOs are copied onto entities including `id`, groups and store.
3. The store argument is authorized, but the object loaded by id is not always compared with it.

## Covered
Admin user create/update/password, public and admin customer create, admin password reset link, store create/update/delete, by-id writes (catalog, product type, tax, variation, option set, variant group, category, price, review, attribute), `/sec/private` paths.

Since 2026-12-19: by-SKU price and inventory reads, ids in content, review and nested description bodies, upload names and how uploaded files are served (SEC-14 to SEC-17), and an anonymous-access test over every mapped `/private` and `/auth` route.

## Not covered yet
- Role checks on `/private` reads other than payment and shipping settings (those and all writes were done 2026-12-23, ADR 0040) and customers' data (2026-12-31, ADR 0053). The rest are classified in `PrivateWriteRolesIntegrationTest`.
- Admin password reset does not apply the password policy.
- Limits shared between server instances. Sign-in and public-route limits, the upload allow-list and the encryption key were done by 2026-12-23 (ADR 0040).
- Platform-wide module writes by store admins (SEC-18).
- No penetration test or dependency vulnerability scan has been run.
