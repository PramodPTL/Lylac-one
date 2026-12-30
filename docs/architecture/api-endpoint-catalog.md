# REST API endpoint catalog

**Read when:** you need to find an existing endpoint before adding or calling one.
**Skip when:** you only need the conventions (see [api-conventions.md](api-conventions.md)).

Paths are relative to `Lylac-one-api/`. **Derived from the controller source** (`sm-shop/src/main/java/com/salesmanager/shop/store/api/**`, `shop/controller/**`) on 2026-12-15. Descriptions come from method and path names plus the `@Operation` annotations; check the controller before relying on a detail. The live contract is `/v3/api-docs` and `/swagger-ui/index.html`.

## How to read this catalog
- **Access** column: `Public` (no token), `Customer` (customer JWT, `/api/v1/auth/**`), `Admin` (admin JWT, `/api/v1/private/**`).
- Almost every endpoint accepts `?store=<code>` (the pharmacy `MerchantStore`) and `?lang=<code>`. Product, category and search endpoints reject a missing `?store=` (see [api-conventions.md](api-conventions.md)).
- `{x}` is a path variable. Endpoints written as `A | B` are the same handler mapped to two paths.
- Base paths: `/api/v1`, `/api/v2` (products and variants), `/api` (Lylac storefront), `/services` (legacy v0, deprecated).

Categories:
1. [Lylac storefront](#1-lylac-storefront) · 2. [Authentication and accounts](#2-authentication-and-accounts) · 3. [Customers](#3-customers) · 4. [Stores and marketplace](#4-stores-and-marketplace) · 5. [Catalog: categories](#5-catalog-categories) · 6. [Catalog: products v1](#6-catalog-products-v1) · 7. [Catalog: products v2 and variants](#7-catalog-products-v2-and-variants) · 8. [Product options, attributes, properties](#8-product-options-attributes-and-property-sets) · 9. [Product groups, manufacturers, types, reviews](#9-product-groups-manufacturers-types-and-reviews) · 10. [Inventory and pricing](#10-inventory-and-pricing) · 11. [Product catalogs](#11-product-catalogs) · 12. [Shopping cart](#12-shopping-cart) · 13. [Checkout, orders, shipping, totals](#13-orders-checkout-shipping-and-totals) · 14. [Payments](#14-payments) · 15. [Shipping configuration](#15-shipping-configuration) · 16. [Tax](#16-tax) · 17. [Content and files](#17-content-and-files) · 18. [Search](#18-search) · 19. [Reference data](#19-reference-data) · 20. [System and configuration](#20-system-and-configuration) · 21. [Static files and images](#21-static-files-and-images) · 22. [Legacy v0](#22-legacy-v0-services-deprecated)

---

## 1. Lylac storefront
Lylac-specific endpoint (`store/api/storefront/StoreFrontApi`). Note: it returns a core-model-based DTO (known leak, see `Lylac-one-api/CLAUDE.md`).

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/api/store/{storeCode}` | Public | Storefront data (branding, settings) for one pharmacy store. |
| GET | `/api/v1/storefront/features` | Public | Which features waiting for outside approval are on: `{offers, reviews, articles, analytics}` ([ADR 0044](../decisions/0044-storefront-feature-switches.md)). |
| GET | `/api/v1/store/offers?store=` | Public | The store's live offer codes with terms; no usage counts. 404 while offers are off (R3, [ADR 0045](../decisions/0045-store-offers-and-invoice-discounts.md)). |
| GET | `/api/v1/store/reviews?store=` | Public | The pharmacy's published reviews and rating (average left out under 3). 404 while reviews are off (R4, [ADR 0046](../decisions/0046-reviews-from-delivered-orders.md)). |
| POST, PUT, DELETE | `/api/v1/auth/orders/{id}/review` | Customer | Review the pharmacy for one of the customer's delivered orders; change it within 30 days; delete it (R4). |
| POST | `/api/v1/auth/reviews/{kind}/{id}/report` | Customer | Report a store or product review with a reason; three customer reports hide it until Lylac-One decides (R4). |
| GET | `/api/v1/private/reviews` | Staff: store roles | The pharmacy's reviews with first name and order number (R4). |
| PUT | `/api/v1/private/reviews/{kind}/{id}/reply` | Staff: store roles | Reply to a review, or change the reply (R4). |
| POST | `/api/v1/private/reviews/{kind}/{id}/report` | Staff: store roles | Report a review to Lylac-One; does not hide it (R4). |
| GET | `/api/v1/private/platform/reviews` | Platform | Reviews by status, reported first (R4). |
| PUT | `/api/v1/private/platform/reviews/{kind}/{id}/status` | Platform | Publish or hide a review with a reason; logged; the rating is worked out again (R4). |
| GET | `/api/v1/articles` | Public | Published health articles from Lylac-One's library, without bodies; `ids` keeps the order given. 404 while articles are off (R5, [ADR 0047](../decisions/0047-health-articles.md)). |
| GET | `/api/v1/articles/{slug}` | Public | A published article with its blocks, reviewer (name and qualification) and related articles; 404 unless published and reviewed in the last 18 months (R5). |
| GET, POST | `/api/v1/private/platform/articles` | Platform | The article library by status; write a draft (R5). |
| GET, PUT | `/api/v1/private/platform/articles/{id}` | Platform | One article; a change to a published one goes to its working copy (R5). |
| POST | `/api/v1/private/platform/articles/{id}/submit`, `/approve`, `/reject`, `/archive`, `/reopen` | Platform | The review workflow; approval needs a checked reviewer and never the author (R5). |
| GET, POST, PUT | `/api/v1/private/platform/reviewers[/{id}]` | Platform | Medical reviewers; the registration number stays private (R5). |
| POST | `/api/v1/leads` | Public | A pharmacy asks for a demo; 201 `{received: true}`, also when the hidden field `website` shows a program sent it (then nothing is saved). At most 10 calls per address in 15 minutes ([ADR 0055](../decisions/0055-brand-pages-inside-the-storefront.md)). |
| POST | `/api/v1/support/tickets` | Public | A visitor sends a support ticket; 201 with its number. Hidden field and limit as for `/leads`. |
| POST | `/api/v1/support/tickets/lookup` | Public | Status and answers for a ticket number and phone, both in the body. One 404 for every mismatch. At most 10 calls per address in 15 minutes. |
| GET, PATCH | `/api/v1/private/platform/leads[/{id}]` | Platform | Demo requests, newest first, by `status`; change the status or Lylac-One's note. |
| GET, PATCH | `/api/v1/private/platform/support/tickets[/{id}]` | Platform | Support inbox with both deadlines; change the status, answer, or add a note. |
| GET | `/api/v1/directory/products?q=&sort=&page=&count=` | Public | Products that need no prescription, from active stores that agreed to be listed ([ADR 0055](../decisions/0055-brand-pages-inside-the-storefront.md)). |
| GET | `/api/v1/directory/stores?city=&q=&page=&count=`, `/api/v1/directory/cities` | Public | The listed stores by name, and the cities they are in with a count. |
| GET, PUT | `/api/v1/private/store/{code}/directory` | Store admin, platform | Whether the store agreed to be listed (`listed`). Store staff (`ADMIN_STORE`) and other stores' admins are refused. |
| POST | `/api/v1/store/events?store=` | Public | Up to 20 storefront counters with no personal field; 202. 404 while analytics are off (R6, [ADR 0048](../decisions/0048-storefront-counters.md)). |
| GET | `/api/v1/private/activity?store=&days=` | Staff: store roles | The pharmacy's approximate storefront activity: sections, products, searches, offers (R6). |
| GET | `/api/v1/private/offers` | Store staff (`ADMIN_STORE`) | The store's offers, newest first, `status` and paging (count up to 50). 404 while offers are off. |
| POST | `/api/v1/private/offers` | Store staff (`ADMIN_STORE`) | Creates an offer: 201; 400 names the first problem; 409 for a code in use. |
| GET | `/api/v1/private/offers/{id}` | Store staff (`ADMIN_STORE`) | One of the store's offers, with `usedCount`, `locked` and `live`; 404 for another store's. |
| PUT | `/api/v1/private/offers/{id}` | Store staff (`ADMIN_STORE`) | Changes an offer; ending is `status: ENDED`. 409 `OFFER_LOCKED` when a used offer's code, kind, value, minimum, maximum or categories would change. |

## 2. Authentication and accounts
Source: `v1/user/AuthenticateUserApi`, `ResetUserPasswordApi`, `v1/customer/AuthenticateCustomerApi`, `ResetCustomerPasswordApi`, `v1/security/SecurityApi`.

### Admin (store and platform users)
| Method | Path | Access | Description |
|---|---|---|---|
| POST | `/api/v1/private/login` | Public | Admin login; returns a JWT. |
| GET | `/api/v1/auth/refresh` | Admin token | Refresh the admin JWT. |
| POST | `/api/v1/user/password/reset/request` | Public | Start an admin password reset (sends an email). |
| GET | `/api/v1/user/{store}/reset/{token}` | Public | Validate a reset token. |
| POST | `/api/v1/user/{store}/password/{token}` | Public | Set a new password with a reset token. |

### Customer
| Method | Path | Access | Description |
|---|---|---|---|
| POST | `/api/v1/customer/register` | Public | Register a customer (shared Lylac-One account). |
| POST | `/api/v1/customer/login` | Public | Customer login; returns a JWT. |
| GET | `/api/v1/auth/customer/refresh` | Customer | Refresh the customer JWT. |
| POST | `/api/v1/auth/customer/password` | Customer | Change the logged-in customer's password. |
| POST | `/api/v1/customer/password/reset/request` | Public | Start a customer password reset. |
| GET | `/api/v1/customer/{store}/reset/{token}` | Public | Validate a reset token. |
| POST | `/api/v1/customer/{store}/password/{token}` | Public | Set a new password with a reset token. |

### Roles and permissions
| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/api/v1/sec/private/{group}/permissions` | Admin | Permissions of a group. |
| GET | `/api/v1/sec/private/permissions` | Admin | Permissions of the current user. |
| GET | `/api/v1/sec/private/groups` | Admin | List user groups (roles). |

## 3. Customers
Source: `v1/customer/CustomerApi`, `CustomerNewsletterApi`, `CustomerReviewApi`, `ShopHistoryApi` (which ignores `?store=`).

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/api/v1/private/customers` | Admin | List customers (paged, filterable). |
| GET | `/api/v1/private/customer/{id}` | Admin | Get a customer. |
| POST | `/api/v1/private/customer` | Admin | Create a customer. |
| PUT | `/api/v1/private/customer/{id}` | Admin | Update a customer. |
| PATCH | `/api/v1/private/customer/{id}/address` | Admin | Update a customer's address. |
| DELETE | `/api/v1/private/customer/{id}` | Admin | Delete a customer. |
| GET | `/api/v1/private/customer/profile` \| `/api/v1/auth/customer/profile` | Admin / Customer | Profile of the logged-in user. |
| PATCH | `/api/v1/auth/customer/address` | Customer | Update own address. Also updates the default saved address, or creates one when the book is empty (ADR 0041). |
| GET | `/api/v1/auth/customer/addresses` | Customer | The signed-in customer's saved addresses, the default first (ADR 0041, Phase 3b). Same at every store. |
| POST | `/api/v1/auth/customer/addresses` | Customer | Adds an address: `{label: HOME|WORK|OTHER, customLabel (OTHER only, ≤40), firstName, lastName?, phone, addressLine, landmark?, city, stateProvince?, country (ISO 2), postalCode (6 digits for IN), defaultAddress?}`. 201; the first one becomes the default. 409 at 10 addresses; 400 with the reason for a bad field. |
| PUT | `/api/v1/auth/customer/addresses/{id}` | Customer | Replaces one of the customer's addresses; the account address follows when it is the default. 404 for any id that is not theirs. |
| DELETE | `/api/v1/auth/customer/addresses/{id}` | Customer | 204. When it was the default, the most recently changed other address becomes the default. 404 for any id that is not theirs. |
| PUT | `/api/v1/auth/customer/addresses/{id}/default` | Customer | 204. Makes the address the default; the account's embedded address follows. 404 for any id that is not theirs. |
| GET | `/api/v1/auth/customer/saved-products?list=WISHLIST|SAVED_FOR_LATER&pharmacy=` | Customer | The signed-in customer's list, newest first (ADR 0042, Phase 2a); `pharmacy` narrows it to one store, `?store=` is ignored. Each item: `productId`, `sku`, `quantity`, `storeCode`, `storeName`, `storeSlug`, `available` and, when available, the `product`. Hidden stores are left out. |
| PUT | `/api/v1/auth/customer/saved-products/{list}/{productId}?store=<product's store>&quantity=` | Customer | Saves a published product of that store: 201 added, 204 already saved (saved for later takes the new quantity, 1 to 999). 404 unknown, unpublished or another store's product; 409 at 100 products; 400 bad list or quantity. |
| DELETE | `/api/v1/auth/customer/saved-products/{list}/{productId}` | Customer | 204, also when it was not saved. |
| GET | `/api/v1/auth/customer/frequent-products` | Customer | The caller's most ordered products at the request store (`store`) in the last 12 months, for "Buy again" (customer frontend 6.5). Orders cancelled or refunded are left out; only products still published at that store; ranked by the number of orders, then the latest order. `count` 1 to 20 (default 8; 400 outside). Items `{product: ReadableProduct, timesOrdered, lastOrdered}`. Other customers' and other stores' orders are never counted. |
| GET | `/api/v1/auth/customer/order-events` | Customer | Every status change of the caller's own orders in the last 90 days, newest first (customer frontend 5.2, N1; derived from the status history, D10). `page` (from 0), `count` (1 to 100, default 20; 400 outside). Items `{id, orderId, store: {code, name, slug}, status, at}`; a history row that keeps the order's status is not a change; no staff comments. |
| GET | `/api/v1/auth/customer/preferences` | Customer | Promotional e-mail choices (5.4, D11): one for Lylac-One (`store: null`) and one for each pharmacy the caller is linked to, `optedIn` false until set; with `consentTextVersion`, `consentText` and `consentTextPlaceholder` (true while the wording is not approved). |
| PUT | `/api/v1/auth/customer/preferences` | Customer | Replaces the choices: `{consentTextVersion, preferences: [{store: code|null, channel: EMAIL, category: PROMOTIONS, optedIn}]}`. 400 for a missing or old consent version, a pharmacy the caller is not linked to, an unknown channel or category, or a choice given twice; a choice left out is removed (no). Nothing is sent from these choices yet, and no admin route reads them. |
| POST | `/api/v1/auth/customer/saved-products/import` | Customer | The device list at sign-in: `{list, items: [{productId, storeCode, quantity?}]}`, at most 100 (400 above). Answers `{added, alreadySaved, skipped}`; unknown, unpublished, foreign products and those over the limit are skipped. |
| GET | `/api/v1/auth/customer/favourite-stores` | Customer | The signed-in customer's saved pharmacies, newest first; stores that are no longer active are left out. |
| PUT, DELETE | `/api/v1/auth/customer/favourite-stores/{pharmacy}` | Customer | Adds (201, or 204 when already there; 404 unknown store; 409 at 100) or removes (204) a pharmacy by its code. |
| PATCH | `/api/v1/auth/customer/` | Customer | Update own profile. |
| DELETE | `/api/v1/auth/customer/` | Customer | Delete own account. |
| POST | `/api/v1/auth/customer/shop-history/interactions` | Customer | Record `{storeCode, interactionType}` (`PRODUCT_VIEW` or `ADD_TO_CART`). 204, also when the view cooldown ignores it; 404 for an unknown or hidden store ([ADR 0025](../decisions/0025-recently-visited-shops.md)). |
| GET | `/api/v1/auth/customer/shop-history` | Customer | Own recently visited shops, newest first. `page` from 0, `count` 1 to 50 (default 5). `number` is the items on the page; more pages while `page + 1 < totalPages`. |
| GET | `/api/v1/shop-history/stores` | Public | Cards for up to 20 store `codes`: code, id, name, slug, logo, status. Hidden and unknown codes are left out. Order not guaranteed. |
| POST | `/api/v1/newsletter` | Public | Subscribe an email to the newsletter. |
| PUT | `/api/v1/newsletter/{email}` | Public | Update a subscription. |
| DELETE | `/api/v1/newsletter/{email}` | Public | Unsubscribe. |
| GET | `/api/v1/customers/{id}/reviews` | Public | Reviews written by a customer. |
| POST | `/api/v1/private/customers/{id}/reviews` | Admin | Add a customer review. |
| PUT | `/api/v1/private/customers/{id}/reviews/{reviewId}` | Admin | Update a customer review (rating and text; answered 500 before audit BUG-01). |
| DELETE | `/api/v1/private/customers/{id}/reviews/{reviewId}` | Admin | Delete a customer review. |

## 4. Stores and marketplace
Source: `v1/store/MerchantStoreApi`, `v1/marketplace/MarketPlaceApi`.

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/api/v1/merchant/store/{code}` | Public | Public store information. |
| GET | `/api/v1/merchant/store/{code}/details` | Public | Detailed public store information. |
| GET | `/api/v1/store/languages` | Public | Languages a store supports. |
| GET | `/api/v1/store/unique` \| `/api/v1/private/store/unique` | Public / Admin | Check that a store code is unique. |
| GET | `/api/v1/nearbyStore` | Public | Find nearby pharmacy stores. |
| GET | `/api/v1/private/store/{code}` | Admin | Get a store. |
| GET | `/api/v1/private/store/{code}/details` | Admin | Get store details. |
| GET | `/api/v1/private/stores` | Admin (SUPERADMIN, ADMIN, ADMIN_RETAILER) | List stores (paged); non-superadmin sees only own store. |
| GET | `/api/v1/private/stores/names` | Admin (same groups) | List store names (lookup); non-superadmin sees only own store. |
| GET | `/api/v1/private/merchant/{code}/stores` | Admin | Stores of a merchant. |
| GET | `/api/v1/private/merchant/{code}/children` | Admin | Child stores of a store. |
| POST | `/api/v1/private/store` | Admin | Create a store. |
| POST | `/api/v1/private/storefront` | Admin | Create a store with its storefront. |
| PUT | `/api/v1/private/store/{code}` | Admin | Update a store. |
| DELETE | `/api/v1/private/store/{code}` | Admin | Delete a store. |
| GET | `/api/v1/private/store/{code}/marketing` | Admin | Get the store's marketing data. |
| POST | `/api/v1/private/store/{code}/marketing` | Admin | Save marketing data. |
| POST | `/api/v1/private/store/{code}/marketing/logo` | Admin | Upload the store logo. |
| DELETE | `/api/v1/private/store/{code}/marketing/logo` | Admin | Remove the store logo. |
| GET | `/api/v1/private/marketplace/{store}` | Admin | Marketplace configuration of a store. |
| POST | `/api/v1/store/signup` | Public, **off by default** (`lylac.signup.enabled`) | Pharmacy self sign-up: creates the store, its owner user, their link and a `DEFAULT` manufacturer (the product form requires one) in one transaction. See [signup](../security/authentication-authorization.md#public-store-signup). |
| GET | `/api/v1/store/signup/email/unique?email=` | Public | Check whether a sign-up email is already used by an admin user (`{"exists": boolean}`; email trimmed and lower-cased; 400 if malformed). |
| GET | `/api/v1/store/{store}/signup/{token}` | Public | Confirm a sign-up token. |

## 5. Catalog: categories
Source: `v1/category/CategoryApi`.

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/api/v1/category` | Public | List categories (tree or flat). With `filter=visible`, `productCount` is the store's published products in the category (storefront plan R1b). |
| GET | `/api/v1/category/id/{id}` | Public | Category by id. |
| GET | `/api/v1/category/{friendlyUrl}` | Public | Category by friendly URL. |
| GET | `/api/v1/category/product/{ProductId}` | Public | Categories of a product. |
| GET | `/api/v1/private/category/unique` | Admin | Check that a category code is unique. |
| POST | `/api/v1/private/category` | Admin | Create a category. |
| PUT | `/api/v1/private/category/{id}` | Admin | Update a category. |
| PATCH | `/api/v1/private/category/{id}/visible` | Admin | Show or hide a category. |
| PUT | `/api/v1/private/category/{id}/move/{parent}` | Admin | Move a category under a new parent. The subcategories of the moved category keep their old depth and lineage; `PUT /private/category/{id}` with the new `parent` works them out again, one category at a time. |
| DELETE | `/api/v1/private/category/{id}` | Admin | Delete a category, its subcategories **and every product in them**, also products that are in other categories. The admin therefore refuses while there are products. |
| POST | `/api/v1/private/category/{id}/image` | Admin (catalogue) | Upload the category's picture (multipart `file`); answers `{path}`. Own store only. |

## 6. Catalog: products v1
Source: `v1/product/ProductApi`, `ProductImageApi`, `ProductRelationshipApi`, `v1/storefront/StorefrontCatalogApi`.

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/api/v1/products` | Public | List or filter products (category, manufacturer, price, paging). `promotable=true` keeps only products the promotion guard allows. |
| GET | `/api/v1/products/best-sellers` | Public | Best sellers of `?store=` by distinct customers over 90 days (at least 5), promotable only; `count` 1 to 12. |
| GET | `/api/v1/private/storefront/classification` | Admin (store) | `{unclassified}`: the store's products with no pharmacy details yet. |
| GET | `/api/v1/product/{id}` \| `/api/v1/products/{id}` | Public | Product by id. |
| GET | `/api/v1/product/{friendlyUrl}` \| `/api/v1/product/friendly/{friendlyUrl}` | Public | Product by friendly URL. |
| POST | `/api/v1/product/{id}/price` | Public | Calculate the price for a selected attribute set. |
| GET | `/api/v1/product/{id}/related` | Public | Related products: the source must be a published product of `?store=` (else 404); lists only that store's published products; `[]` when none. `type=BUNDLED_ITEM` lists "Bought together", promotable products only; another `type` answers 400 (storefront plan R2). |
| GET | `/api/v1/private/product/{id}/related` | Store staff (catalogue) | The product's links of `type` (`RELATED_ITEM` or `BUNDLED_ITEM`), hidden products included, with `published` (R2). |
| POST | `/api/v1/private/product/{id}/related/{relatedId}` | Store staff (catalogue) | Links another product of the store: 201; 404 for another store's product, 400 for itself or more than 10 of a type, 409 when linked (R2). |
| DELETE | `/api/v1/private/product/{id}/related/{relatedId}` | Store staff (catalogue) | Removes the link: 204, 404 when there is none (R2). |
| GET | `/api/v1/product/{productId}/images` | Public | Images of a product. |
| GET | `/api/v1/private/product/unique` | Admin | Check that a SKU is unique. |
| POST | `/api/v1/private/product` | Admin | Create a product. |
| PUT | `/api/v1/private/product/{id}` | Admin | Update a product. |
| PATCH | `/api/v1/private/product/{id}` | Admin | Partial product update. |
| DELETE | `/api/v1/private/product/{id}` | Admin | Delete a product. |
| POST | `/api/v1/private/product/{productId}/category/{categoryId}` | Admin | Add a product to a category. |
| DELETE | `/api/v1/private/product/{productId}/category/{categoryId}` | Admin | Remove a product from a category. |
| POST | `/api/v1/private/product/{id}/image` | Admin | Upload a product image (multipart). |
| PATCH | `/api/v1/private/product/{id}/image/{imageId}` | Admin | Update image metadata. |
| DELETE | `/api/v1/private/product/{id}/image/{imageId}` | Admin | Remove an image from a product. |
| DELETE | `/api/v1/private/product/image/{id}` | Admin | Delete an image by id. |

## 7. Catalog: products v2 and variants
Source: `v2/product/ProductApiV2`, `ProductVariantApi`, `ProductVariantGroupApi`, `ProductVariationApi`.

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/api/v2/products` | Public | List products (v2 model). |
| GET | `/api/v2/products/category/{friendlyUrl}` | Public | Products of a category. |
| GET | `/api/v2/product/{sku}` | Public | Product by SKU. |
| GET | `/api/v2/product/name/{friendlyUrl}` \| `/api/v2/product/friendly/{friendlyUrl}` | Public | Product by friendly URL. |
| POST | `/api/v2/private/product` | Admin | Create a product. |
| GET | `/api/v2/private/product/{id}` | Admin | Get a product. |
| PUT | `/api/v2/private/product/{id}` | Admin | Update a product. |
| PATCH | `/api/v2/private/product/{sku}` | Admin | Partial update by SKU. |
| DELETE | `/api/v2/private/product/{id}` | Admin | Delete a product. |
| POST | `/api/v2/private/product/inventory` | Admin | Create a product with its inventory. |
| POST | `/api/v2/private/product/{productId}/variant` | Admin | Create a variant. |
| GET | `/api/v2/private/product/{id}/variants` | Admin | List variants of a product. |
| GET | `/api/v2/private/product/{id}/variant/{variantId}` | Admin | Get a variant. |
| GET | `/api/v2/private/product/{id}/variant/{sku}/unique` | Admin | Check variant SKU uniqueness. |
| PUT | `/api/v2/private/product/{id}/variant/{variantId}` | Admin | Update a variant. |
| DELETE | `/api/v2/private/product/{id}/variant/{variantId}` | Admin | Delete a variant. |
| POST | `/api/v2/private/product/{id}/{variantId}/image` | Admin | Add an image to a variant. |
| POST | `/api/v2/private/product/productVariantGroup` | Admin | Create a variant group. |
| GET | `/api/v2/private/product/productVariantGroup/{id}` | Admin | Get a variant group. |
| PUT | `/api/v2/private/product/productVariantGroup/{id}` | Admin | Update a variant group. |
| DELETE | `/api/v2/private/product/productVariantGroup/{id}` | Admin | Delete a variant group. |
| GET | `/api/v2/private/product/{id}/productVariantGroup` | Admin | Variant groups of a product. |
| POST | `/api/v2/private/product/productVariantGroup/{id}/image` | Admin | Upload a variant group image. |
| DELETE | `/api/v2/private/product/productVariantGroup/{id}/image/{imageId}` | Admin | Remove a variant group image. |
| POST | `/api/v2/product/{id}/variation` | Public | Resolve the variant for chosen variations. |
| GET | `/api/v2/category/{id}/variations` | Public | Variations available in a category. |
| POST | `/api/v2/private/product/variation` | Admin | Create a variation. |
| GET | `/api/v2/private/product/variations` | Admin | List variations. |
| GET | `/api/v2/private/product/variation/{variationId}` | Admin | Get a variation. |
| GET | `/api/v2/private/product/variation/unique` | Admin | Check variation code uniqueness. |
| PUT | `/api/v2/private/product/variation/{variationId}` | Admin | Update a variation. |
| DELETE | `/api/v2/private/product/variation/{variationId}` | Admin | Delete a variation. |

## 8. Product options, attributes and property sets
Source: `v1/product/ProductAttributeOptionApi`, `ProductPropertySetApi`. All Admin.

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/private/product/options` | List options. |
| GET | `/api/v1/private/product/options/values` | List option values. |
| POST | `/api/v1/private/product/option` | Create an option. |
| GET | `/api/v1/private/product/option/{id}` | Get an option. |
| GET | `/api/v1/private/product/option/unique` | Check option code uniqueness. |
| PUT | `/api/v1/private/product/option/{optionId}` | Update an option. |
| DELETE | `/api/v1/private/product/option/{optionId}` | Delete an option. |
| POST | `/api/v1/private/product/option/value` | Create an option value. |
| GET | `/api/v1/private/product/option/value/{id}` | Get an option value. |
| GET | `/api/v1/private/product/option/value/unique` | Check option value code uniqueness. |
| PUT | `/api/v1/private/product/option/value/{id}` | Update an option value. |
| DELETE | `/api/v1/private/product/option/value/{id}` | Delete an option value. |
| POST | `/api/v1/private/product/option/value/{id}/image` | Upload an option value image. |
| DELETE | `/api/v1/private/product/option/value/{id}/image` | Remove an option value image. |
| GET | `/api/v1/private/product/{id}/attributes` | Attributes of a product. |
| GET | `/api/v1/private/product/{id}/attribute/{attributeId}` | Get one attribute. |
| POST | `/api/v1/private/product/{id}/attribute` | Add an attribute. |
| POST | `/api/v1/private/product/{id}/attributes` | Add several attributes. |
| PUT | `/api/v1/private/product/{id}/attribute/{attributeId}` | Update an attribute. |
| DELETE | `/api/v1/private/product/{id}/attribute/{attributeId}` | Delete an attribute. |
| GET | `/api/v1/private/product/property/set` | List property sets. |
| POST | `/api/v1/private/product/property/set` | Create a property set. |
| GET | `/api/v1/private/product/property/set/{id}` | Get a property set. |
| GET | `/api/v1/private/product/property/set/unique` | Check code uniqueness. |
| PUT | `/api/v1/private/product/property/set/{id}` | Update a property set. |
| DELETE | `/api/v1/private/product/property/set/{id}` | Delete a property set. |

## 9. Product groups, manufacturers, types and reviews
Source: `v1/product/ProductGroupApi`, `ProductManufacturerApi`, `ProductTypeApi`, `ProductReviewApi`.

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/api/v1/products/group/{code}` | Public | Products in a group (for example featured). `promotable=true` keeps only products the promotion guard allows. |
| GET | `/api/v1/private/product/groups`  | Admin | List groups. |
| POST | `/api/v1/private/products/group` | Admin | Create a group. |
| PATCH | `/api/v1/private/products/group/{code}` | Admin | Update a group. |
| DELETE | `/api/v1/private/products/group/{code}` | Admin (own store or SUPERADMIN) | Delete a product group. Moved from the public `DELETE /api/v1/products/group/{code}`, which no longer exists. |
| POST | `/api/v1/private/products/{productId}/group/{code}` | Admin | Add a product to a group. |
| DELETE | `/api/v1/private/products/{productId}/group/{code}` | Admin | Remove a product from a group. |
| GET | `/api/v1/manufacturers` | Public | List manufacturers, each with its logo `image` path when set. |
| POST | `/api/v1/private/manufacturer/{id}/image` | Admin (catalogue) | Upload the brand's logo (multipart `file`); answers `{path}`. Own store only. |
| GET | `/api/v1/manufacturer/{id}` | Public | Get a manufacturer. |
| GET | `/api/v1/category/{id}/manufacturer` | Public | Manufacturers in a category. |
| GET | `/api/v1/private/manufacturers` | Admin | List manufacturers (admin view). |
| GET | `/api/v1/private/manufacturer/unique` | Admin | Check code uniqueness. |
| POST | `/api/v1/private/manufacturer` | Admin | Create a manufacturer. |
| PUT | `/api/v1/private/manufacturer/{id}` | Admin | Update a manufacturer. |
| DELETE | `/api/v1/private/manufacturer/{id}` | Admin | Delete a manufacturer. |
| GET | `/api/v1/private/product/types` | Admin | List product types. |
| GET | `/api/v1/private/product/type/{id}` | Admin | Get a type. |
| GET | `/api/v1/private/product/type/unique` | Admin | Check code uniqueness. |
| POST | `/api/v1/private/product/type` | Admin | Create a type. |
| PUT | `/api/v1/private/product/type/{id}` | Admin | Update a type. |
| DELETE | `/api/v1/private/product/type/{id}` | Admin | Delete a type. |
| GET | `/api/v1/product/{id}/reviews` | Public | Reviews of a product the store has published, safe fields only (`ReadablePublicReview`); 404 otherwise. While reviews are on (R4), only published reviews from delivered orders. |
| POST | `/api/v1/private/products/{id}/reviews` \| `/api/v1/auth/products/{id}/reviews` | Admin / Customer | Add a review. While reviews are off the customer route answers 403; while on (R4) it needs a delivered order holding the product, and the admin route answers 403. 409 for a duplicate. |
| PUT | `/api/v1/private/products/{id}/reviews/{reviewid}` \| `/api/v1/auth/products/{id}/reviews/{reviewid}` | Admin / Customer | Update a review. While reviews are off the customer route answers 403; while on (R4) the author edits within 30 days and the admin route answers 403. |
| DELETE | `/api/v1/private/products/{id}/reviews/{reviewid}` \| `/api/v1/auth/products/{id}/reviews/{reviewid}` | Admin / Customer | Delete a review. While reviews are on (R4), only the author deletes; the admin route answers 403. |

## 10. Inventory and pricing
Source: `v1/product/ProductInventoryApi`, `ProductPriceApi`. All Admin.

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/private/product/inventory` | List inventory across products. |
| GET | `/api/v1/private/product/{sku}/inventory` | Inventory of a product. |
| POST | `/api/v1/private/product/{productId}/inventory` | Create an inventory entry. |
| PUT | `/api/v1/private/product/{productId}/inventory/{id}` | Update an inventory entry. |
| DELETE | `/api/v1/private/product/{productId}/inventory/{id}` | Delete an inventory entry. |
| GET | `/api/v1/private/product/{sku}/prices` | All prices of a product. |
| GET | `/api/v1/private/product/{sku}/price/{priceId}` | Get a product price. |
| POST | `/api/v1/private/product/{sku}/price` | Create a product price. |
| DELETE | `/api/v1/private/product/{sku}/price/{priceId}` | Delete a product price. |
| GET | `/api/v1/private/product/{sku}/inventory/{inventoryId}/price` | Prices of an inventory entry. |
| POST | `/api/v1/private/product/{sku}/inventory/{inventoryId}/price` | Create an inventory price. |
| PUT | `/api/v1/private/product/{sku}/inventory/{inventoryId}/price/{priceId}` | Update an inventory price. |

## 11. Product catalogs
Source: `v1/catalog/CatalogApi`. All Admin.

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/private/catalogs` | List catalogs. |
| GET | `/api/v1/private/catalog/unique` | Check code uniqueness. |
| POST | `/api/v1/private/catalog` | Create a catalog. |
| GET | `/api/v1/private/catalog/{id}` | Get a catalog. |
| PATCH | `/api/v1/private/catalog/{id}` | Update a catalog. |
| DELETE | `/api/v1/private/catalog/{id}` | Delete a catalog. |
| POST | `/api/v1/private/catalog/{id}` | Add an entry to a catalog. |
| GET | `/api/v1/private/catalog/{id}/entry` | List catalog entries. |
| DELETE | `/api/v1/private/catalog/{id}/entry/{entryId}` | Remove an entry. |

## 12. Shopping cart
Source: `v1/shoppingCart/ShoppingCartApi`, `AccountCartApi`. Carts are identified by `{code}`. Since customer frontend Phase 2b ([ADR 0042](../decisions/0042-saved-products-and-account-carts.md)) a cart may belong to a customer. Every route that takes a cart code or id first checks, with a read that changes nothing, that the cart is at the request's store, has no owner or is the caller's, and is still open for writes, pricing and checkout. One 404 "Cart not found" covers unknown, another store's and another owner's carts; an ordered cart answers 409 to writes and still reads. The public `/api/v1/cart` routes reach carts with no owner only.

| Method | Path | Access | Description |
|---|---|---|---|
| POST | `/api/v1/cart` | Public | Create a cart (optionally with items). |
| GET | `/api/v1/cart/{code}` | Public | Get a cart. |
| PUT | `/api/v1/cart/{code}` | Public | Add or update items in a cart. |
| POST | `/api/v1/cart/{code}/multi` | Public | Add several items. |
| POST | `/api/v1/cart/{code}/promo/{promo}` | Public | Apply an offer code (R3): checked first; 400 with `errorCode` when it gives nothing, nothing stored; 429 after 20 tries in 15 minutes; 404 while offers are off (ADR 0044). |
| DELETE | `/api/v1/cart/{code}/promo` | Public | Remove the offer code (R3); 404 while offers are off. |
| DELETE | `/api/v1/cart/{code}/product/{sku}` | Public | Remove an item. |
| POST | `/api/v1/customers/{id}/cart` | Public (as coded) | Deprecated; always refuses ("no longer supported"). |
| GET | `/api/v1/auth/customer/carts` | Customer | The caller's open carts, one per pharmacy, newest first: `code`, `storeCode`, `storeName`, `storeSlug`, `currency`, `itemCount`, `updated`. Hidden stores are left out. |
| POST | `/api/v1/auth/cart` | Customer | Adds an item to the caller's open cart at `?store=` (the quantity is added to the line), or starts one owned by the caller. 201. |
| GET | `/api/v1/auth/cart/{code}` | Customer | The caller's cart, or one with no owner. |
| PUT | `/api/v1/auth/cart/{code}` | Customer | Sets a line's quantity (0 removes it). 201; 409 when ordered. |
| DELETE | `/api/v1/auth/cart/{code}/product/{sku}` | Customer | Removes a line; the cart, or no body when it is now empty. |
| POST | `/api/v1/auth/cart/{code}/promo/{promo}` | Customer | Applies an offer code, as the public route (R3). |
| DELETE | `/api/v1/auth/cart/{code}/promo` | Customer | Removes the offer code (R3). |
| GET | `/api/v1/auth/cart/{code}/delivery` | Customer | Delivery and pickup priced for the caller's cart (as `/api/v1/cart/{code}/delivery`). |
| POST | `/api/v1/auth/cart/{code}/claim` | Customer | At sign-in: a cart with no owner at `?store=` becomes the caller's, or, when the caller already has an open cart there, its lines are added to that cart (each capped at the stock on hand) and it is deleted. Answers `{cart, merged, reduced}` (`reduced`: SKUs lowered to stock). The caller's own cart answers as is; another customer's, an ordered or an unknown cart 404. Runs under a lock on the customer row; a database index allows one open cart per customer and store. |

## 13. Orders, checkout, shipping and totals
Source: `v1/order/OrderApi`, `OrderShippingApi`, `OrderTotalApi`, `OrderStatusHistoryApi`.

| Method | Path | Access | Description |
|---|---|---|---|
| POST | `/api/v1/cart/{code}/checkout` | Public | Guest checkout of a cart; creates an order. |
| POST | `/api/v1/auth/cart/{code}/checkout` | Customer | Checkout as a logged-in customer. Optional `deliveryAddressId` names one of the customer's saved addresses (ADR 0041): the order takes a copy of it and delivery is priced for its PIN code; the account address is not changed. Another customer's id answers 404 and no order is made. |
| GET | `/api/v1/auth/customer/orders` | Customer | The caller's orders at every store, newest first; `page`, `count` (1 to 100), optional `status` (comma-separated order statuses; unknown is 400) and `pharmacy` (a store code; unknown is an empty list). Filters only narrow the caller's own orders. |
| GET | `/api/v1/auth/orders` | Customer | Customer's orders at `?store=`; `page` (from 0) and `count` (1 to 100, default 100). |
| GET | `/api/v1/auth/orders/{id}` | Customer | One of the customer's orders; 404 for another customer's, another store's or an order with no customer. Carries `invoice` (`{available, number, date}`; null when the store is not on the ERP) and `creditNote` (only once issued). |
| POST | `/api/v1/auth/orders/{id}/cancel` | Customer | The customer cancels their own order while it is still placed (`ORDERED`, D6). Body `{"reason": "ORDERED_BY_MISTAKE"|"CHANGED_MIND"|"DELIVERY_TOO_SLOW"|"FOUND_ELSEWHERE"|"OTHER", "note": "with OTHER, at most 200"}`, both optional (D8). 200 with the order; 404 not yours or another store's; 409 no longer cancellable; 400 bad reason or note. Stock comes back as for any cancel; the store is e-mailed. |
| GET | `/api/v1/auth/orders/{id}/invoice` | Customer | The GST invoice of the customer's own order as issued (PDF, `attachment`, `no-store`). One 404 for not found, not yours, another store's code, a store not on the ERP and not issued yet. Takes no invoice id. |
| GET | `/api/v1/auth/orders/{id}/credit-note` | Customer | The credit note of the customer's own invoiced order that was cancelled (PDF), same checks as the invoice (N3). |
| GET | `/api/v1/private/orders` | Admin | List store orders (paged, filterable). |
| GET | `/api/v1/private/orders/{id}` | Admin | Get an order. |
| GET | `/api/v1/private/orders/customers/{id}` | Admin | Orders of a customer. |
| PATCH | `/api/v1/private/orders/{id}/customer` | Admin | Update the order's customer details. |
| PUT | `/api/v1/private/orders/{id}/status` | Admin | Change the order status. |
| GET | `/api/v1/private/orders/{id}/history` | Admin | Order status history. |
| POST | `/api/v1/private/orders/{id}/history` | Admin | Add a status history entry. |
| POST | `/api/v1/cart/{code}/shipping` | Public | Shipping quote for a cart with no owner. |
| GET | `/api/v1/auth/cart/{code}/shipping` | Customer | Shipping quote for the caller's cart or one with no owner; 401 without a customer. |
| GET | `/api/v1/cart/{code}/total` | Public | Order totals (taxes, shipping, discounts) of a cart with no owner. |
| GET | `/api/v1/auth/cart/{id}/total` | Customer | Order totals for the caller's cart or one with no owner, loaded at the request's store. |

## 14. Payments
Source: `v1/order/OrderPaymentApi`, `v1/payment/PaymentApi`, `v1/configurations/ConfigurationsApi`.

| Method | Path | Access | Description |
|---|---|---|---|
| POST | `/api/v1/cart/{code}/payment/init` | Public | Initialize a payment for a cart. |
| POST | `/api/v1/auth/cart/{code}/payment/init` | Customer | Initialize a payment as a customer. |
| GET | `/api/v1/private/orders/{id}/payment/nextTransaction` | Admin | Next allowed transaction for an order. |
| GET | `/api/v1/private/orders/{id}/payment/transactions` | Admin | Payment transactions of an order. |
| GET | `/api/v1/private/orders/payment/capturable` | Admin | Orders ready for capture. |
| POST | `/api/v1/private/orders/{id}/authorize` | Admin | Authorize a payment. |
| POST | `/api/v1/private/orders/{id}/capture` | Admin | Capture a payment. |
| POST | `/api/v1/private/orders/{id}/refund` | Admin | Refund a payment. |
| GET | `/api/v1/private/modules/payment` | Admin | List payment modules. |
| GET | `/api/v1/private/modules/payment/{code}` | Admin | Get a payment module. |
| POST | `/api/v1/private/modules/payment` | Admin | Configure a payment module. |
| GET | `/api/v1/private/configurations/payment` | Admin | Payment configuration. |
| POST | `/api/v1/private/configurations/payment` | Admin | Save payment configuration. |

## 15. Shipping configuration
Source: `v1/shipping/ShippingConfigurationApi`, `ShippingExpeditionApi`. `GET /api/v1/shipping/country` is public; the rest are Admin.

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/shipping/country` | Countries the store ships to (public). |
| GET | `/api/v1/private/configurations/shipping` | Shipping configuration. |
| GET | `/api/v1/private/shipping/expedition` | Expedition settings. |
| POST | `/api/v1/private/shipping/expedition` | Save expedition settings. |
| GET | `/api/v1/private/shipping/origin` | Shipping origin address. |
| POST | `/api/v1/private/shipping/origin` | Save the origin address. |
| GET | `/api/v1/private/shipping/packages` | List packages. |
| GET | `/api/v1/private/shipping/package/{code}` | Get a package. |
| POST | `/api/v1/private/shipping/package` | Create a package. |
| PUT | `/api/v1/private/shipping/package/{code}` | Update a package. |
| DELETE | `/api/v1/private/shipping/package/{code}` | Delete a package. |
| GET | `/api/v1/private/modules/shipping` | List shipping modules. |
| GET | `/api/v1/private/modules/shipping/{code}` | Get a shipping module. |
| POST | `/api/v1/private/modules/shipping` | Configure a shipping module. |

## 16. Tax
Source: `v1/tax/TaxClassApi`, `TaxRatesApi`. All Admin.

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/private/tax/class` | List tax classes. |
| GET | `/api/v1/private/tax/class/{code}` | Get a tax class. |
| GET | `/api/v1/private/tax/class/unique` | Check code uniqueness. |
| POST | `/api/v1/private/tax/class` | Create a tax class. |
| PUT | `/api/v1/private/tax/class/{id}` | Update a tax class. |
| DELETE | `/api/v1/private/tax/class/{id}` | Delete a tax class. |
| GET | `/api/v1/private/tax/rates` | List tax rates. |
| GET | `/api/v1/private/tax/rate/{id}` | Get a tax rate. |
| GET | `/api/v1/private/tax/rate/unique` | Check code uniqueness. |
| POST | `/api/v1/private/tax/rate` | Create a tax rate. |
| PUT | `/api/v1/private/tax/rate/{id}` | Update a tax rate. |
| DELETE | `/api/v1/private/tax/rate/{id}` | Delete a tax rate. |

## 17. Content and files
Source: `v1/content/ContentApi`, `ContentAdministrationApi`.

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/api/v1/content/pages` \| `/api/v1/private/content/pages` | Public / Admin | List content pages. |
| GET | `/api/v1/content/pages/{code}` | Public | Page by code. |
| GET | `/api/v1/content/pages/name/{name}` | Public | Page by name. |
| GET | `/api/v1/content/summary` | Public | Content summaries. |
| GET | `/api/v1/content/boxes` \| `/api/v1/private/content/boxes` | Public / Admin | List content boxes. |
| GET | `/api/v1/content/boxes/{code}` | Public | Box by code. |
| GET | `/api/v1/content/images` | Public | List content images. |
| DELETE | `/api/v1/content/folder` | Public (as coded) | Delete a content folder. **Review:** destructive endpoint outside `/private`. |
| GET | `/api/v1/content/images/download` | Public | Download a content image. |
| GET | `/api/v1/private/content/any/{code}` | Admin | Any content by code. |
| GET | `/api/v1/private/contents/any` | Admin | List all content. |
| GET | `/api/v1/private/content/boxes/{code}` | Admin | Box by code. |
| GET | `/api/v1/private/content/box/{code}/exists` | Admin | Check a box code exists. |
| GET | `/api/v1/private/content/page/{code}/exists` | Admin | Check a page code exists. |
| POST | `/api/v1/private/content/page` | Admin | Create a page. |
| PUT | `/api/v1/private/content/page/{id}` | Admin | Update a page. |
| DELETE | `/api/v1/private/content/page/{id}` | Admin | Delete a page. |
| POST | `/api/v1/private/content/box` | Admin | Create a box. |
| PUT | `/api/v1/private/content/box/{id}` | Admin | Update a box. |
| DELETE | `/api/v1/private/content/box/{id}` | Admin | Delete a box. |
| PUT | `/api/v1/private/content/{id}` | Admin | Update content by id. |
| DELETE | `/api/v1/private/content/{id}` | Admin | Delete content by id. |
| DELETE | `/api/v1/private/content/` | Admin | Delete content (by query). |
| POST | `/api/v1/private/file` | Admin | Upload one file. |
| POST | `/api/v1/private/files` | Admin | Upload several files (multipart). |
| GET | `/api/v1/private/content/list` | Admin | List files in the content store. |
| GET | `/api/v1/private/content/folder` | Admin | List a folder. |
| POST | `/api/v1/private/content/images/add` | Admin, content or store roles | Add an image (multipart). Stored as `<random>-<cleaned name>`; answers `name` and `path`. |
| POST | `/api/v1/private/content/images/rename` | Admin | Rename an image. |
| DELETE | `/api/v1/private/content/images/remove` | Admin | Remove an image. |

## 18. Search
Source: `v1/search/SearchApi`. Database search scoped to `?store=` (OpenSearch removed).

| Method | Path | Access | Description |
|---|---|---|---|
| POST | `/api/v1/search` | Public | Search products (published only; `count` 1 to 200). |
| POST | `/api/v1/search/autocomplete` | Public | Search suggestions (published only, 15 names). |

## 19. Reference data
Source: `v1/references/ReferencesApi`. All Public.

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/languages` | Supported languages. |
| GET | `/api/v1/country` | Countries. |
| GET | `/api/v1/zones` | Zones (states) of a country. |
| GET | `/api/v1/currency` | Currencies. |
| GET | `/api/v1/measures` | Weight and size units. |

## 20. System and configuration
Source: `v1/system/*`, `v1/configurations/CacheApi`, `DefaultController`.

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/` | Public | Default landing response. |
| GET | `/api/v1/config` | Public | Public configuration for clients. |
| POST | `/api/v1/contact` | Public | Send a contact message to the store. |
| POST | `/api/v1/private/optin` | Admin | Create an opt-in. |
| POST | `/api/v1/private/system/search/index` | Admin | Rebuild the search index. |
| DELETE | `/api/v1/private/cache/store/{storeId}/clear` | Admin | Clear the cache of a store. |
| GET | `/error` | Public | Error page handler. |

Spring Boot Actuator and OpenAPI are also exposed: `/actuator/health`, `/v3/api-docs`, `/swagger-ui/index.html`.

## 21. Static files and images
Source: `shop/controller/ImagesController`, `FilesController`. Served outside `/api`; used by `<img>` tags and downloads.

| Method | Path | Description |
|---|---|---|
| GET | `/static/files/{storeCode}/{fileName}.{extension}` | A store file. |
| GET | `/admin/files/downloads/{storeCode}/{fileName}.{extension}` | A store download file. |
| GET | `/static/files/{storeCode}/{imageType}/{imageName}.{extension}` | A store image by type. |
| GET | `/static/{storeCode}/{imageType}/{productCode}/{imageName}.{extension}` | A product or option image. |
| GET | `/static/products/{storeCode}/{productCode}/{imageSize}/{imageName}.{extension}` | A product image in a size. |
| GET | `/static/products/{storeCode}/{productCode}/{imageName}.{extension}` | A product image (default size). |

## 22. Legacy v0 (`/services`, deprecated)
Source: `v0/store/StoreContactRESTController`, `v0/system/SystemRESTController`. Do not use for new work.

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/services/public/{store}` | Public | Store information. |
| POST | `/services/public/{store}/contact` | Public | Store contact message. |
| POST | `/services/private/system/module` | Refused (SEC-01) | Upload a system module definition (text/plain). |
| POST | `/services/private/system/optin` | Refused (SEC-01) | Create an opt-in. |
| DELETE | `/services/private/system/optin/{code}` | Refused (SEC-01) | Delete an opt-in. |
| POST | `/services/private/system/optin/{code}/customer` | Refused (SEC-01) | Add a customer to an opt-in. |

---

## Findings while building this catalog
- **Destructive endpoints outside `/private`** (so no admin authentication chain matches them): `DELETE /api/v1/content/folder` (`DELETE /api/v1/products/group/{code}` moved to `/api/v1/private/products/group/{code}`). It needs a check of its in-method authorization. See [authentication-authorization.md](../security/authentication-authorization.md).
- Product group queries misbehave on Hibernate 7: `GET /private/product/groups` returns nothing (`product=null` becomes `PRODUCT_ID=null`), and the store-scoped `getByGroup` inner-joins the related product, so a group with no products is not found (and so not deleted). Not fixed with the delete route change.
- `POST /api/v1/customers/{id}/cart` sits outside `/auth`; confirm it verifies the customer.
- `ProductApi` declares `PATCH /private/product/{id}` twice (an "Update product inventory" handler and a second partial-update handler); the same path is mapped twice, so requests may resolve ambiguously. Needs a check.
- Order, cart and customer endpoints that belong to the shared-account model ([ADR 0004](../decisions/0004-platform-wide-customer-accounts.md), [ADR 0005](../decisions/0005-shared-cart-split-into-store-orders.md)) are listed as they exist today; this catalog does not describe the target design.
- Maintain this file when a controller changes (endpoint count: about 380).
