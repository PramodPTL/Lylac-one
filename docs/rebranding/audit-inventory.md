# Rebranding audit inventory

Every file with "shopizer" (any case) on `main` at `5df9c643` (2026-12-30), with the number of matching lines. Categories and what happens to each: [rebranding-plan.md](rebranding-plan.md). Binary assets found by file name: `Lylac-one-admin-web/src/assets/img/shopizer-logo-1.png`, `shopizer-logo2.png`, `Lylac-one-admin-web/src/assets/shopizer_logo.svg` (none referenced by code), `Lylac-one-api/sm-shop/src/main/resources/static/favicon.ico` (Shopizer's icon).

| Category | Files | Lines |
|---|---|---|
| User-facing | 1 | 1 |
| Internal: source code (mostly comments) | 55 | 66 |
| Technical: Maven build files | 7 | 64 |
| Technical: config, resources and build | 16 | 44 |
| Technical: test code and fixtures | 27 | 51 |
| Kept: Flyway migration comments (checksums) | 4 | 6 |
| Docs and dev tooling | 49 | 227 |
| Docs: decision records and archive (historical, kept) | 31 | 105 |

### User-facing

- `Lylac-one-api/sm-shop/src/main/resources/banner.txt` (1)

### Internal: source code (mostly comments)

- `Lylac-One_Frontend/e2e/journeys.spec.ts` (1)
- `Lylac-One_Frontend/e2e/stub-api/server.mjs` (1)
- `Lylac-One_Frontend/src/modules/cart/lib/cartEngine.test.ts` (1)
- `Lylac-One_Frontend/src/modules/cart/lib/cartEngine.ts` (1)
- `Lylac-One_Frontend/src/modules/cart/services/cart.service.ts` (1)
- `Lylac-one-api/lylac-erp/src/main/java/com/lylac/erp/access/domain/ErpPermissions.java` (1)
- `Lylac-one-api/lylac-erp/src/main/java/com/lylac/erp/access/domain/UserBranchRole.java` (1)
- `Lylac-one-api/lylac-erp/src/main/java/com/lylac/erp/catalog/domain/ProductProfile.java` (3)
- `Lylac-one-api/lylac-erp/src/main/java/com/lylac/erp/catalog/infrastructure/StoreProductQuery.java` (1)
- `Lylac-one-api/lylac-erp/src/main/java/com/lylac/erp/inventory/application/ErpOrderInventoryHook.java` (1)
- `Lylac-one-api/lylac-erp/src/main/java/com/lylac/erp/organisation/application/BusinessSetup.java` (1)
- `Lylac-one-api/lylac-erp/src/main/java/com/lylac/erp/organisation/application/OrganisationService.java` (1)
- `Lylac-one-api/sm-core-model/src/main/java/com/salesmanager/core/model/content/FileContentType.java` (1)
- `Lylac-one-api/sm-core-model/src/main/java/com/salesmanager/core/model/storefront/PharmacyProduct.java` (1)
- `Lylac-one-api/sm-core-model/src/main/java/com/salesmanager/core/model/storefront/offer/OrderProductDiscount.java` (1)
- `Lylac-one-api/sm-core-model/src/main/java/com/salesmanager/core/model/storefront/review/ProductReviewDetail.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/configuration/CacheConfiguration.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/configuration/CoreApplicationConfiguration.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/configuration/ModulesConfiguration.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/modules/cms/content/ContentAssetsManager.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/modules/cms/content/gcp/GCPStaticContentAssetsManagerImpl.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/modules/cms/migration/CmsFilesImportRunner.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/modules/cms/product/aws/S3ProductContentFileManager.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/modules/cms/product/gcp/GCPProductContentFileManager.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/modules/integration/payment/impl/BeanStreamPayment.java` (2)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/modules/integration/shipping/impl/UPSShippingQuote.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/modules/order/total/ManufacturerShippingCodeOrderTotalModuleImpl.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/services/customer/CustomerService.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/services/reference/init/InitializationDatabaseImpl.java` (2)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/services/storefront/StorefrontFeatures.java` (1)
- `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/utils/ProductPriceUtils.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/admin/security/UserServicesImpl.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/application/config/DocumentationConfiguration.java` (3)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/application/config/ShopApplicationConfiguration.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/application/config/ShopizerPropertiesConfig.java` (3)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/constants/ApplicationConstants.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/constants/Constants.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/filter/CorsFilter.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/filter/CorsOriginPolicy.java` (2)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/init/data/InitializationLoader.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/filter/StorefrontStoreParamInterceptor.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v0/system/SystemRESTController.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/content/ContentAdministrationApi.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/search/SearchApi.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/system/ModulesApi.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/facade/email/OrderStatusEmails.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/facade/email/QueuedEmails.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/facade/signup/StoreSignupFacadeImpl.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/utils/AbstractimageFilePath.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/utils/EmailTemplatesUtils.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/utils/FilePathUtils.java` (1)
- `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/utils/ImageFilePath.java` (1)
- `Lylac-one-api/tools/demo-seed/seed.mjs` (1)
- `Lylac-one-api/tools/files-migration/src/main/java/com/lylacone/tools/filesmigration/FilesExport.java` (2)
- `share-demo.mjs` (2)

### Technical: Maven build files

- `Lylac-one-api/lylac-erp/pom.xml` (4)
- `Lylac-one-api/pom.xml` (9)
- `Lylac-one-api/sm-core-model/pom.xml` (11)
- `Lylac-one-api/sm-core-modules/pom.xml` (11)
- `Lylac-one-api/sm-core/pom.xml` (7)
- `Lylac-one-api/sm-shop-model/pom.xml` (12)
- `Lylac-one-api/sm-shop/pom.xml` (10)

### Technical: config, resources and build

- `Lylac-one-admin-web/angular.json` (4)
- `Lylac-one-admin-web/package-lock.json` (2)
- `Lylac-one-admin-web/package.json` (2)
- `Lylac-one-admin-web/proxy.conf.json` (1)
- `Lylac-one-api/docker-compose.yml` (3)
- `Lylac-one-api/sm-core/src/main/resources/profiles/aws/shopizer-core.properties` (3)
- `Lylac-one-api/sm-core/src/main/resources/shopizer-core.properties` (2)
- `Lylac-one-api/sm-core/src/main/resources/spring/shopizer-core-config.xml` (3)
- `Lylac-one-api/sm-core/src/main/resources/spring/shopizer-core-context.xml` (5)
- `Lylac-one-api/sm-core/src/main/resources/spring/shopizer-core-modules.xml` (2)
- `Lylac-one-api/sm-shop/Dockerfile` (2)
- `Lylac-one-api/sm-shop/src/main/resources/application-postgres.yml` (6)
- `Lylac-one-api/sm-shop/src/main/resources/application.properties` (4)
- `Lylac-one-api/sm-shop/src/main/resources/database.properties.example` (2)
- `Lylac-one-api/sm-shop/src/main/resources/shopizer-properties.properties` (2)
- `Lylac-one-api/sm-shop/src/main/resources/spring/shopizer-servlet-context.xml` (1)

### Technical: test code and fixtures

- `Lylac-one-api/sm-core/src/test/java/com/salesmanager/test/configuration/ConfigurationTest.java` (1)
- `Lylac-one-api/sm-core/src/test/java/com/salesmanager/test/modules/aws/S3AssetsManagersTest.java` (4)
- `Lylac-one-api/sm-core/src/test/java/com/salesmanager/test/modules/aws/SesEmailSenderTest.java` (1)
- `Lylac-one-api/sm-core/src/test/java/com/salesmanager/test/utils/ImportIntegrationModule.java` (2)
- `Lylac-one-api/sm-core/src/test/java/com/salesmanager/test/utils/SendEmailTest.java` (2)
- `Lylac-one-api/sm-core/src/test/resources/application.properties` (2)
- `Lylac-one-api/sm-core/src/test/resources/shopizer-core.properties` (4)
- `Lylac-one-api/sm-core/src/test/resources/shopizer-properties.properties` (1)
- `Lylac-one-api/sm-core/src/test/resources/spring/test-shopizer-context.xml` (2)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/shop/store/security/HandSignedTokens.java` (2)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/ErpInventoryIntegrationTest.java` (1)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/ErpIsolationSuiteTest.java` (1)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/ErpPlatformIntegrationTest.java` (3)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/RemoveFrenchMigrationTest.java` (1)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/common/ServicesTestSupport.java` (1)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/qa/SignInThrottleIntegrationTest.java` (1)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/security/AdminStoreClaimIntegrationTest.java` (1)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/security/AdminUserNameUniquenessIntegrationTest.java` (3)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/security/BasicAuthRefusedIntegrationTest.java` (3)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/security/EndpointAuthorizationInventoryIntegrationTest.java` (1)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/security/TokenSecretsIntegrationTest.java` (1)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/store/SignupEmailAvailabilityIntegrationTest.java` (2)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/store/StoreSignupIntegrationTest.java` (1)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/tenancy/AccountTakeoverIntegrationTest.java` (2)
- `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/unit/security/InitialAdminPasswordTest.java` (1)
- `Lylac-one-api/sm-shop/src/test/resources/application-test.properties` (4)
- `Lylac-one-api/sm-shop/src/test/resources/database.properties` (3)

### Kept: Flyway migration comments (checksums)

- `Lylac-one-api/sm-shop/src/main/resources/db/migration-postgresql/V30__store_offers.sql` (1)
- `Lylac-one-api/sm-shop/src/main/resources/db/migration-postgresql/V32__store_reviews.sql` (3)
- `Lylac-one-api/sm-shop/src/main/resources/db/migration-postgresql/V37__remove_french.sql` (1)
- `Lylac-one-api/sm-shop/src/main/resources/db/migration-postgresql/V7__pharmacy_product.sql` (1)

### Docs and dev tooling

- `AGENTS.md` (6)
- `Lylac-one-admin-web/README.md` (3)
- `Lylac-one-api/CLAUDE.md` (4)
- `Lylac-one-api/README.md` (23)
- `QA/ARCHITECTURE_RISKS.md` (1)
- `QA/BUG_TRACKER.md` (2)
- `QA/MASTER_TEST_PLAN.md` (1)
- `QA/TEST_PROGRESS.md` (1)
- `QA/api-probe/probe.mjs` (3)
- `QA/tools/render-plan.mjs` (2)
- `QA/v2-demo/screenshots.mjs` (1)
- `QA/v2-demo/seed.mjs` (2)
- `README.md` (1)
- `docs/README.md` (3)
- `docs/api-development/API_MASTER_PLAN.md` (1)
- `docs/architecture/admin-architecture.md` (2)
- `docs/architecture/api-conventions.md` (1)
- `docs/architecture/backend-architecture.md` (6)
- `docs/architecture/data-model.md` (3)
- `docs/architecture/storefront-experience-architecture.md` (5)
- `docs/architecture/system-overview.md` (15)
- `docs/audit/ANTIGRAVITY_FRONTEND_E2E_WORKFLOW_REVIEW.md` (3)
- `docs/audit/CODEX_BACKEND_ARCHITECTURE_SECURITY_REVIEW.md` (5)
- `docs/audit/FRONTEND_REMEDIATION_REPORT_2026-12-23.md` (1)
- `docs/audit/LYLAC_ONE_COMPLETE_FEATURE_AUDIT.md` (14)
- `docs/customer-frontend/customer-frontend-enhancement-master-plan.md` (3)
- `docs/customer-frontend/customer-frontend-phase-3-plan.md` (1)
- `docs/customer-frontend/customer-frontend-phase-4-plan.md` (1)
- `docs/customer-frontend/storefront-experience-progress.md` (6)
- `docs/development/coding-standards.md` (2)
- `docs/development/git-workflow.md` (1)
- `docs/development/stack-modernization-plan.md` (3)
- `docs/development/testing-strategy.md` (1)
- `docs/development/upgrade-progress/admin.md` (4)
- `docs/development/upgrade-progress/backend.md` (46)
- `docs/product/product-brief.md` (4)
- `docs/system-audit/ANTIGRAVITY_AUDIT.md` (3)
- `docs/system-audit/BACKEND_AUDIT.md` (1)
- `docs/system-audit/MASTER_PLAN.md` (1)
- `docs/system-audit/PROJECT_ARCHITECTURE.md` (1)
- `docs/system-audit/REQUIREMENTS_TRACEABILITY.md` (1)
- `docs/ui-ux-modernization/PLAN.md` (5)
- `docs/ui-ux-modernization/THEMES_PLAN.md` (1)
- `docs/v2/build-status.md` (1)
- `docs/v2/decisions-log.md` (2)
- `docs/v2/erp-architecture.md` (14)
- `docs/v2/gap-analysis.md` (7)
- `docs/v2/implementation-plan.md` (5)
- `docs/v2/open-decisions.md` (4)

### Docs: decision records and archive (historical, kept)

- `docs/archive/README.md` (1)
- `docs/archive/erp-vision-removed-2026-12-12.md` (23)
- `docs/archive/shopizer-architecture-analysis-2026-12-12.md` (11)
- `docs/decisions/0001-shopizer-as-backend-foundation.md` (9)
- `docs/decisions/0002-application-split-admin-storefront.md` (5)
- `docs/decisions/0003-merchantstore-is-the-tenant-boundary.md` (5)
- `docs/decisions/0004-platform-wide-customer-accounts.md` (2)
- `docs/decisions/0005-shared-cart-split-into-store-orders.md` (1)
- `docs/decisions/0006-public-store-urls-use-store-slug.md` (2)
- `docs/decisions/0007-modernize-stack-to-current-lts.md` (2)
- `docs/decisions/0008-v1-payment-collected-offline.md` (3)
- `docs/decisions/0017-customer-store-links.md` (3)
- `docs/decisions/0019-online-payment-per-pharmacy.md` (2)
- `docs/decisions/0020-pharmacy-delivers-with-order-status-tracking.md` (2)
- `docs/decisions/0021-pharmacy-product-extension-and-prescriptions.md` (5)
- `docs/decisions/0023-phone-otp-then-social-sign-in.md` (2)
- `docs/decisions/0026-bring-erp-into-scope-for-v2.md` (4)
- `docs/decisions/0027-pharmacy-business-and-branch-are-merchant-stores.md` (1)
- `docs/decisions/0028-erp-module-schema-api-and-test-database.md` (3)
- `docs/decisions/0029-batch-inventory-and-online-order-reservations.md` (1)
- `docs/decisions/0030-accounting-book-journals-and-stock-valuation.md` (1)
- `docs/decisions/0031-gst-rates-calculation-and-tax-snapshot.md` (1)
- `docs/decisions/0033-sales-invoices-counter-sessions-and-returns.md` (1)
- `docs/decisions/0034-payments-cash-bank-and-expenses.md` (1)
- `docs/decisions/0041-customer-address-book.md` (2)
- `docs/decisions/0044-storefront-feature-switches.md` (1)
- `docs/decisions/0045-store-offers-and-invoice-discounts.md` (2)
- `docs/decisions/0046-reviews-from-delivered-orders.md` (4)
- `docs/decisions/0047-health-articles.md` (2)
- `docs/decisions/0050-list-paging-filtering-and-sorting.md` (2)
- `docs/decisions/README.md` (1)


## Remaining references after phases 1 to 5

`git grep -Ii shopizer` after phase 5 still finds matches, by design. Every one falls under one of these:

| Remaining | Where | Why it stays |
|---|---|---|
| Attribution | READMEs ("Built on Shopizer"), ADR 0053, `Lylac-one-admin-web/README.md`, poms' `<developers>`, `<scm>`, `<distributionManagement>`, `pom.xml` description | Credit and license (kept on purpose) |
| Upstream code described in comments | ~60 Java, TypeScript and SQL comments ("beside Shopizer's ORDER_PRODUCT", "a Shopizer cart belongs to one store") | Technically accurate; tells readers which code is upstream |
| Applied Flyway migrations | `V7`, `V30`, `V32`, `V37` comments | Checksums |
| Decision records, archive, upgrade and audit logs | `docs/decisions/`, `docs/archive/`, `docs/development/upgrade-progress/`, `docs/audit/`, `docs/system-audit/`, `QA/*.md` | Historical records |
| Third-party dependency | `shopizer-payment-square-spring-boot-starter`, `logging.level.com.shopizer` (its package) | Published by Shopizer |
| Dead sample code | `BeanStreamPayment.java` commented test request | Upstream code, not run |
| Waiting on the owner (plan §1.3) | A1 jar name (`finalName`, Dockerfile, READMEs, `CLAUDE.md`, root README); A2 `com.shopizer:shopizer` coordinates; A3 DB name/user defaults (`application-postgres.yml`, `docker-compose.yml`, `database.properties.example`); A4 seed store name, store e-mail and `admin@shopizer.com` (with tests, `tools/demo-seed`, `QA/`, `share-demo.mjs`); A5 `shopizer.*` property keys; A6 bucket defaults; A7 OpenAPI group `shopizer`; A8 `shopizer-core-*.xml`, `shopizer-core.properties`, `shopizer-properties`, `bundles/shopizer`, `ShopizerPropertiesConfig`, test `test-shopizer-context.xml` | Each can break something outside the code |
