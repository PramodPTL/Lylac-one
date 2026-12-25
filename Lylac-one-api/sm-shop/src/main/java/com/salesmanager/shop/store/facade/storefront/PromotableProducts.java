package com.salesmanager.shop.store.facade.storefront;

import java.util.List;
import java.util.stream.Collectors;

import com.salesmanager.core.business.services.storefront.PromotionGuard;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.catalog.product.ReadableProductList;

/**
 * Keeps only products the promotion guard allows in a guarded row (storefront plan §9.1). The
 * products must carry their pharmacy details ({@code PharmacyProductFacade.attach}); a product
 * without details is left out.
 */
public final class PromotableProducts {

  private PromotableProducts() {}

  public static boolean isPromotable(ReadableProduct product) {
    return product != null && product.getPharmacy() != null
        && PromotionGuard.isPromotable(product.getPharmacy().isPrescriptionRequired(),
            product.getPharmacy().getDrugSchedule());
  }

  public static ReadableProductList keepPromotable(ReadableProductList list) {
    if (list == null) {
      return null;
    }
    List<ReadableProduct> kept = list.getProducts().stream().filter(PromotableProducts::isPromotable)
        .collect(Collectors.toList());
    list.setProducts(kept);
    list.setNumber(kept.size());
    list.setRecordsTotal(kept.size());
    list.setTotalPages(1);
    return list;
  }
}
