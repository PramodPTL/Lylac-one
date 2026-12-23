# API changelog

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
