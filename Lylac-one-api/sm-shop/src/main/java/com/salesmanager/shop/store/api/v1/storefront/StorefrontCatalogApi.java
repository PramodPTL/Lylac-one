package com.salesmanager.shop.store.api.v1.storefront;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.services.storefront.PromotionGuard;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.catalog.product.ReadableProductList;
import com.salesmanager.shop.store.api.exception.RestApiException;
import com.salesmanager.shop.store.facade.storefront.StorefrontCatalogFacade;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;

/** Home page section data (storefront plan R1). */
@RestController
@RequestMapping("/api/v1")
public class StorefrontCatalogApi {

  private final StorefrontCatalogFacade catalog;
  private final PromotionGuard promotionGuard;

  public StorefrontCatalogApi(StorefrontCatalogFacade catalog, PromotionGuard promotionGuard) {
    this.catalog = catalog;
    this.promotionGuard = promotionGuard;
  }

  /** Best sellers by distinct customers in the last 90 days, at least 5; empty below that. */
  @GetMapping("/products/best-sellers")
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, required = true, schema = @Schema(type = "string")) })
  public ReadableProductList bestSellers(@RequestParam(value = "count", defaultValue = "10") int count,
      @Parameter(hidden = true) MerchantStore merchantStore, @Parameter(hidden = true) Language language) {
    if (count < 1 || count > StorefrontCatalogFacade.BEST_SELLERS_MAX) {
      throw new RestApiException("400", "count must be from 1 to " + StorefrontCatalogFacade.BEST_SELLERS_MAX);
    }
    return catalog.bestSellers(merchantStore, language, count);
  }

  /** How many of the store's products cannot be promoted yet because no pharmacy details are saved. */
  @GetMapping("/private/storefront/classification")
  @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
  public Map<String, Long> classification(@Parameter(hidden = true) MerchantStore merchantStore) {
    return Map.of("unclassified", promotionGuard.countUnclassified(merchantStore));
  }
}
