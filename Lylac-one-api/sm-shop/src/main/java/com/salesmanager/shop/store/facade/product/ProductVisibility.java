package com.salesmanager.shop.store.facade.product;

import java.util.Date;

import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * Whether a shopper may see a product on a store's public pages: it belongs to that store and is
 * published (available, and its available date has come). Customer frontend release 0.
 */
public final class ProductVisibility {

  private ProductVisibility() {}

  public static boolean isPublishedIn(Product product, MerchantStore store, Date now) {
    if (product == null || store == null || store.getId() == null) {
      return false;
    }
    if (product.getMerchantStore() == null || !store.getId().equals(product.getMerchantStore().getId())) {
      return false;
    }
    if (!product.isAvailable()) {
      return false;
    }
    Date availableFrom = product.getDateAvailable();
    return availableFrom == null || !availableFrom.after(now);
  }
}
