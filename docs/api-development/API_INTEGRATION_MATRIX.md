# API integration matrix

The feature-by-feature matrix (admin and storefront call → controller → result) is [system-audit/API_INTEGRATION_MATRIX.md](../system-audit/API_INTEGRATION_MATRIX.md), with fixes recorded in the [issues log](../system-audit/ISSUES_LOG.md). The route → facade/service → consumer view is [API_INVENTORY.md](API_INVENTORY.md). This page holds what changed since.

| Feature | Endpoint | Controller → service → data | Frontend today |
|---|---|---|---|
| Sort and price/stock filters | `GET /api/v1/products` (new optional parameters) | `ProductApi` → `ProductService.listByStore` → `ProductRepositoryImpl` | Storefront does not send them yet; its calls are unchanged |
| Store dashboard counts | `GET /api/v1/private/store/{code}/statistics` | `MerchantStoreApi` → `StoreFacade` → `StoreStatisticsService` → `StoreStatisticsRepository` | No admin screen yet |
| Slug availability | `GET /api/v1/private/store/slug/availability` | `MerchantStoreApi` → `StoreFacade` → `MerchantStoreService` | Admin store form does not call it yet |
| Admin file manager list | `GET /api/v1/private/content/folder` | `ContentAdministrationApi` → `ContentFacade` | Fixed: it called `/v1/content/folder`, which does not exist |

The reverse check (frontend paths with no backend route) found only the file manager call above. It matches text, so a path assembled from several variables could be missed.
