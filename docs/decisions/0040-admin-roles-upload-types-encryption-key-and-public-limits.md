# 0040. Admin write roles, upload types, the encryption key and public route limits

- **Status:** Accepted
- **Date:** 2026-12-23
- **Decided by:** owner (Pramod Patel)
- **Related:** [review](../audit/CODEX_BACKEND_ARCHITECTURE_SECURITY_REVIEW.md), [authentication-authorization.md](../security/authentication-authorization.md), [ADR 0015](0015-separate-customer-and-admin-token-secrets.md), issues SEC-09, BE-5, BE-11, BE-12

## Context and problem
Most v1 admin writes checked the store but not the role, uploads had no type allow-list, the key that encrypts payment and shipping settings was committed, and public routes that create accounts or send mail had no limit.

## Decision
1. **Roles for `/api/v*/private/**` writes.** `SUPERADMIN`, `ADMIN` and `ADMIN_RETAILER` may do all of them on their store. Otherwise: `ADMIN_CATALOGUE` catalogue, products, price, stock, product reviews; `ADMIN_CONTENT` pages and files; `ADMIN_STORE` tax, payment, shipping and store settings; `ADMIN_ORDER` orders, capture, refund, customers. Every admin may edit their own account. Platform cache is `SUPERADMIN` only. One interceptor enforces this (`PrivateWriteRoles`); handler checks may be stricter. ERP routes keep their own permissions. **Reads of payment and shipping settings** (`/private/modules`, `/private/shipping`, `/private/configurations`) return integration keys, so they need the same roles as writing them; other private reads check the store only.
2. **Uploads:** PNG, JPEG, GIF and WebP by content, with a matching extension; PDF also for content files. Enforced where files are stored.
3. **Encryption key:** `LYLAC_ENCRYPTION_KEY`, required outside `dev`; the old committed key is refused. Stored settings are entered again, not migrated.
4. **Public limits:** 10 calls per address per 15 minutes on customer registration, both password-reset requests, store signup and the contact forms.

## Alternatives considered
- **Tax, payment and shipping for the three admin roles only:** not chosen; `ADMIN_STORE` manages them.
- **Images only:** would stop PDF content files.
- **Re-encrypting stored settings with the new key:** not chosen; settings can be re-entered.
- **Limits at the proxy only:** nothing would enforce them in the application.

## Consequences and trade-offs
- Catalogue, content and order staff can no longer change store settings. This narrows the admin web change that let every store role edit its store; the admin web still shows the form, and saving answers 403.
- Saved payment and shipping settings, local ones included, cannot be read with the new key and must be entered again.
- CSS, text, SVG and other files can no longer be uploaded. Files already stored are untouched.
- The limits are per server instance, and behind a proxy need `server.forward-headers-strategy`.
- Not yet true for all of shipping: the shipping origin, package and expedition handlers have an older, stricter check that admits only `SUPERADMIN`, `ADMIN` and `ADMIN_RETAILER`, so `ADMIN_STORE` can neither read nor change those. *Update 2026-12-31: true now; these handlers admit `ADMIN_STORE`, as decision 1 says (audit LYL-BE-001).*
- A new admin write needs a rule in `PrivateWriteRoles`; a test fails without one.
- *Update 2026-12-31: [ADR 0057](0057-order-staff-read-customers.md) narrows "other private reads check the store only": four reads of customers' data need `ADMIN_ORDER` too.*
