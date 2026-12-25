# API changelog

## 2026-12-25 (storefront plan R2)
Additive unless marked.
- `GET /api/v1/product/{id}/related`: new optional `type`, `RELATED_ITEM` (the default, as before) or `BUNDLED_ITEM` ("Bought together"); any other value answers 400. The `BUNDLED_ITEM` list keeps only products the promotion guard allows (no prescription, and no schedule or OTC). Both lists keep only the store's published products, in the order they were linked.
- `GET /api/v1/private/product/{id}/related?type=`: new. The product's links of that type for the store's staff, hidden products included, each with `id`, `sku`, `name` and `published`.
- `POST /api/v1/private/product/{id}/related/{relatedId}?type=`: new. Links another of the store's products; 201. 404 when either product is another store's or missing, 400 for the product itself or for an 11th link of a type, 409 for a link that exists.
- `DELETE /api/v1/private/product/{id}/related/{relatedId}?type=`: new. Removes the link; 204, 404 when there is none.

## 2026-12-25 (storefront plan R1b)
Additive unless marked.
- `GET /api/v1/products/best-sellers?store=&count=1..12`: new. The store's best sellers by distinct customers over 90 days (at least 5, cancelled and refunded orders left out), promotable products only; 400 for a count outside 1 to 12. An empty list below the threshold.
- `GET /api/v1/private/storefront/classification?store=`: new. `{unclassified}`, how many of the store's products have no pharmacy details yet.
- `GET /api/v1/products` and `GET /api/v1/products/group/{code}`: new optional `promotable=true`, which keeps only products the promotion guard allows (no prescription, and no schedule or OTC).
- `GET /api/v1/category` with `filter=visible`: `productCount` now holds the number of the store's published products directly in each category (it was always 0). Admin lists are unchanged.
- `PUT /api/v1/private/store/{code}/storefront`: **behaviour change** for sections whose settings carry `"v": 1` (the new home page editor): each is checked by type (known types and settings keys, this store's categories, brands, products and groups only, typed links, dates, limits, at most 8 product rows switched on) and refused with 400 naming the section by position. A banner, slide or hero may lead only to a product that may be promoted. Sections without `v` keep today's checks. Stored sections of a type the server does not know are kept when a save leaves them out.

## 2026-12-25 (storefront plan R1a)
Additive unless marked.
- `POST /api/v1/private/category/{id}/image` and `POST /api/v1/private/manufacturer/{id}/image`: new. Upload a category picture or brand logo for the store in `?store=`; answer 201 `{path}`, 404 for another store's category or brand.
- `GET /api/v1/category` (and other category reads) return `image`; `GET /api/v1/manufacturers` returns `image`.
- `POST /api/v1/private/content/images/add`: answers `name` and `path` too. **Behaviour change:** the file is stored as `<12 hex>-<cleaned name>` instead of the uploaded name, so a second upload of the same name no longer replaces the first. Store roles (`ADMIN_STORE`) may now upload here.
- **Behaviour change:** `GET /static/files/{store}/{type}/{name}` answers 404 for a missing file (it answered a stand-in picture). Files with the new unique names are sent with `Cache-Control: public, max-age=31536000, immutable`. Product picture routes are unchanged.

## 2026-12-25 (storefront plan R0)
- **Breaking:** `GET /api/v1/product/{id}/reviews` returns `ReadablePublicReview` (`id`, `rating`, `text`, `month` as `yyyy-MM`, `firstName`, `verified`, `edited`, `reply`, `repliedAt`) instead of `ReadableProductReview`. The reviewer's email, sign-in name, phone, addresses and last name are no longer returned (problem P1). The product must be published in the store named by `?store=`, else 404 (P2).
- **Behaviour change:** `POST` and `PUT /api/v1/auth/products/{id}/reviews[/{reviewId}]` answer 403: customers cannot write product reviews until release R4 (P8). A customer can still delete their own review.
- **Behaviour change:** `POST /api/v1/private/products/{id}/reviews` uses the product in the path for the duplicate check (P10), answers 409 for a duplicate (was 500) and 404 for another store's product. It used to treat every new review as an edit and fail.
- Fixed: deleting a product review recalculates the product's average and count from the stored reviews (P9).

## 2026-12-23
Additive. No existing request or response changed.

- `GET`/`PUT /api/v1/private/store/{code}/storefront`: new. Reads and saves a store's theme (`themeConfig`), business hours (`businessHours`) and homepage sections (`homepageSections`) for a signed-in admin of that store.
- `GET /api/v1/private/product/{sku}/prices`, `.../price/{priceId}` and `.../inventory/{inventoryId}/price`: each price also returns `price`, `discountedPrice`, `discountStartDate`, `discountEndDate` (`yyyy-MM-dd`) and `inventoryId`, so it can be edited and sent back.

## 2026-12-19
Additive unless marked. No existing request or response field changed.

- `GET /api/v1/products`: new optional `sort` (`price_asc`, `price_desc`, `newest`), `minPrice`, `maxPrice`, `inStock`. Bad values answer 400. The price used is the default price of the product, or its special price while that runs; option and variant surcharges are not included.
- `GET /api/v1/private/store/{code}/statistics`: new.
- `GET /api/v1/private/store/slug/availability`: new.
- **Behaviour change:** `POST /services/private/system/module` is refused (403) to everyone but the platform admin.
- Fixed: `available=false` product count included other stores' products.
- Fixed: `PUT .../reviews/{reviewId}` answered 503 for every edit because it inserted a second review. It now changes the stored one and recalculates the product rating.
- Fixed: some product reads (including `GET /products/{id}`) always returned a rating and rating count of 0; they now return the stored values.
- Admin: the file manager now lists through `/v1/private/content/folder`.
