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
- Role checks on most `/private` writes (SEC-09): needs an owner decision on who may do what.
- Admin password reset does not apply the password policy.
- Rate limiting, the committed encryption key (`secretKey`), upload type allow-list (BACKEND_AUDIT.md).
- Platform-wide module writes by store admins (SEC-18).
- No penetration test or dependency vulnerability scan has been run.
