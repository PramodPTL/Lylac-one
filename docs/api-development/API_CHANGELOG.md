# API changelog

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
