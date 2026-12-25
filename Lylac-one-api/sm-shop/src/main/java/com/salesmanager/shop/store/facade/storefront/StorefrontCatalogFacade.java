package com.salesmanager.shop.store.facade.storefront;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.storefront.BestSellerService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.catalog.product.ReadableProductList;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.controller.items.facade.ProductItemsFacade;
import com.salesmanager.shop.store.controller.pharmacy.PharmacyProductFacade;
import com.salesmanager.shop.store.facade.product.ProductVisibility;

/** Catalogue reads for home page sections (storefront plan R1): best sellers. */
@Component
public class StorefrontCatalogFacade {

  public static final int BEST_SELLERS_MAX = 12;

  private final BestSellerService bestSellers;
  private final ProductService productService;
  private final ProductItemsFacade productItems;
  private final PharmacyProductFacade pharmacyProducts;

  public StorefrontCatalogFacade(BestSellerService bestSellers, ProductService productService,
      ProductItemsFacade productItems, PharmacyProductFacade pharmacyProducts) {
    this.bestSellers = bestSellers;
    this.productService = productService;
    this.productItems = productItems;
    this.pharmacyProducts = pharmacyProducts;
  }

  /**
   * The store's best sellers that are published here and may be promoted, best first. Empty below
   * the threshold of distinct customers; the counts are never returned.
   */
  public ReadableProductList bestSellers(MerchantStore store, Language language, int count) {
    int wanted = Math.max(1, Math.min(BEST_SELLERS_MAX, count));
    Date now = new Date();
    List<Long> ids = new ArrayList<>();
    for (String sku : bestSellers.getSkus(store)) {
      Product product;
      try {
        product = productService.getBySku(sku, store);
      } catch (ServiceException e) {
        product = null;
      }
      if (ProductVisibility.isPublishedIn(product, store, now)) {
        ids.add(product.getId());
      }
    }
    ReadableProductList list;
    try {
      list = ids.isEmpty() ? new ReadableProductList() : productItems.listItemsByIds(store, language, ids, 0, 0);
    } catch (Exception e) {
      throw new ServiceRuntimeException("Could not read the best sellers", e);
    }
    pharmacyProducts.attach(list.getProducts());
    Map<Long, ReadableProduct> byId = list.getProducts().stream()
        .filter(PromotableProducts::isPromotable)
        .collect(Collectors.toMap(ReadableProduct::getId, Function.identity(), (a, b) -> a));
    List<ReadableProduct> ordered = ids.stream().map(byId::get).filter(p -> p != null).limit(wanted)
        .collect(Collectors.toList());
    ReadableProductList result = new ReadableProductList();
    result.setProducts(ordered);
    result.setNumber(ordered.size());
    result.setRecordsTotal(ordered.size());
    result.setTotalPages(1);
    return result;
  }
}
