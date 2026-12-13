package com.salesmanager.shop.store.api.v1.configurations;

import jakarta.inject.Inject;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import com.salesmanager.core.business.utils.CacheUtils;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.controller.store.facade.StoreFacade;
import com.salesmanager.shop.store.controller.user.facade.UserFacade;

/**
 * REST controller for cache management operations.
 * Provides an endpoint to clear specific caches or the entire cache for a merchant store.
 * Interacts with StoreFacade and CacheUtils.
 */
@RestController
@RequestMapping(value = "/api/v1")
public class CacheApi {

  private static final Logger LOGGER = LoggerFactory.getLogger(CacheApi.class);

  @Inject
  private StoreFacade storeFacade;

  @Inject
  private CacheUtils cache;

  @Inject
  private UserFacade userFacade;

  /**
   * Endpoint to clear the cache for a specific store.
   * If cacheKey is provided, clears that specific key; otherwise, clears all cache for the store.
   */
  @DeleteMapping(value = "/private/cache/store/{storeId}/clear")
  public @ResponseBody ResponseEntity<String> clearCache(@PathVariable("storeId") String storeCode,
      @RequestParam(name = "cacheKey", required = false) String cacheKey) {

    // Was under /auth/**, where any customer token could clear any store's cache.
    // Now admin-only, and the admin must belong to the store (SUPERADMIN passes).
    String authenticatedUser = userFacade.authenticatedUser();
    if (authenticatedUser == null) {
      throw new UnauthorizedException();
    }
    if (!userFacade.authorizedStore(authenticatedUser, storeCode)) {
      throw new UnauthorizedException("User " + authenticatedUser + " not authorized for store " + storeCode);
    }

    try {
      MerchantStore merchantStore = storeFacade.get(storeCode);
      StringBuilder key =
          new StringBuilder().append(merchantStore.getId()).append("_").append(cacheKey);

      if (StringUtils.isNotEmpty(cacheKey)) {
        cache.removeFromCache(key.toString());
      } else {
        cache.removeAllFromCache(merchantStore);
      }
    } catch (Exception e) {
      LOGGER.error("Error while clearning cache {}", e.getCause());
      throw new ServiceRuntimeException("Error while clearing cache");
    }

    return new ResponseEntity<>(HttpStatus.OK);
  }

}
