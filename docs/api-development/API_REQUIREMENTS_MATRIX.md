# API requirements matrix

2026-12-19. "Exists" means a mapped route was found in [API_INVENTORY.md](API_INVENTORY.md); it does not mean the workflow was run against a live system. Routes are under `/api/v1` unless shown.

Status: **Exists**, **Added** (this work), **Partial**, **Decision** (needs the owner), **Out** (outside v1 scope, [product brief](../product/product-brief.md)).

## Accounts and users
| Feature | Status | Route or gap |
|---|---|---|
| Customer register, login, logout, token refresh | Exists | `/customer/register`, `/customer/login`, `/customer/logout`, `/auth/customer/refresh` |
| Forgot and reset password | Exists | `/customer/password/reset/request`, `/customer/{store}/password/{token}`; admin equivalents under `/user` |
| Change password, profile, update, delete account | Exists | `/auth/customer/password`, `/auth/customer/profile`, `/auth/customer/` |
| Unique email | Exists | Registration answers 409 |
| Email verification | Decision | Nothing sends or checks a verification; needs a product and mail decision |
| Admin users, roles, permissions | Partial | `/private/user*`, `/sec/private/*`; which role may do what is undecided (SEC-09) |
| Store owner self-registration | Exists, off by default | `POST /store/signup` when `lylac.signup.enabled=true` ([public store signup](../security/authentication-authorization.md#public-store-signup)). No email check, rate limit or store verification |

## Stores
| Feature | Status | Route or gap |
|---|---|---|
| Create, update, delete, read, by slug | Exists | `/private/store`, `/merchant/store/{code}`, `/store/slug/{slug}` |
| Store code availability | Exists | `/private/store/unique` |
| Web address (slug) availability | **Added** | `GET /private/store/slug/availability?slug=&code=` |
| Branding, theme, contact, hours, delivery, homepage | Exists in the API | Fields of the store body; the admin has no screens for most (INT-7) |
| Activate or deactivate | Partial | `profile.acceptingOrders`; no decision on hiding a whole store |

## Catalog
| Feature | Status | Route or gap |
|---|---|---|
| Product and category create, update, delete, images, descriptions, brands, variants | Exists | `ProductApi`, `ProductApiV2`, `CategoryApi`, manufacturer and variant routes |
| Search, filter by category, brand, name, option | Exists | `GET /products`, `POST /search` |
| Sort by price or newest; price range; in stock | **Added** | `GET /products?sort=price_asc\|price_desc\|newest&minPrice=&maxPrice=&inStock=true` |
| Sort by popularity | Decision | Needs a definition of "popular" |
| Featured and related products | Exists | `/products/group/FEATURED_ITEM`, `/product/{id}/related` |
| Prescription indicator | Decision | [ADR 0021](../decisions/0021-pharmacy-product-extension-and-prescriptions.md) is Proposed |

## Customer features
| Feature | Status | Route or gap |
|---|---|---|
| One billing and one delivery address | Exists | `/auth/customer/address` |
| Several addresses | Decision | Schema change; needs an ADR |
| Wishlist, recently viewed, search history | Decision | Kept in the browser today; server storage needs a product decision |
| Notifications | Decision | Nothing stores or sends them |
| Order history and details across stores | Exists | `/auth/customer/orders`, `/auth/orders/{id}` |

## Cart, checkout, orders
| Feature | Status | Route or gap |
|---|---|---|
| Add, change, remove, read, totals | Exists | `/cart*`, `/cart/{code}/total` |
| Validate cart, price and availability changes | Partial | Checkout refuses what cannot be sold; no separate "what changed" call, and no earlier price is stored |
| Delivery or pickup, checkout, offline payment | Exists | `/cart/{code}/delivery`, `/cart/{code}/checkout`, `/auth/cart/{code}/checkout` ([ADR 0008](../decisions/0008-v1-payment-collected-offline.md)) |
| Online payment | Out | ADR 0019 is Proposed |
| Order status and history for the store | Exists | `/private/orders*` |
| Cancellation by the customer | Decision | Which statuses allow it, and what happens to stock |
| Reorder | Exists (client) | The storefront adds the order's SKUs to the cart |

## Reviews, admin, analytics
| Feature | Status | Route or gap |
|---|---|---|
| Product reviews and ratings | Exists (editing fixed) | `/product/{id}/reviews`, `/auth/products/{id}/reviews`. Deleting a review does not recalculate the product's average or count |
| Review moderation | Partial | A store admin can delete; no approval queue |
| Store dashboard counts | **Added** | `GET /private/store/{code}/statistics` |
| Sales and revenue reports | Decision | Which order statuses count as a sale; taxes, refunds |
| Platform-wide statistics | Decision | Which figures the platform admin needs |

## Decisions needed, in order of weight
1. Which admin role may change what (SEC-09).
2. Customer order cancellation rules.
3. What counts as a sale, for reports.
4. Turning on store self-registration, and what it still needs (email check, rate limits, verification).
5. Several addresses, server wishlist, notifications, email verification: in or out of v1.
