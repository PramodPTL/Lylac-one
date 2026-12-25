package com.salesmanager.shop.store.facade.storefront;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.pricing.PricingService;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.relationship.ProductRelationshipService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.description.ProductDescription;
import com.salesmanager.core.model.catalog.product.relationship.ProductRelationship;
import com.salesmanager.core.model.catalog.product.relationship.ProductRelationshipType;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.storefront.relation.ReadableProductRelation;
import com.salesmanager.shop.populator.catalog.ReadableProductPopulator;
import com.salesmanager.shop.store.api.exception.ConflictException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.store.facade.product.ProductVisibility;
import com.salesmanager.shop.store.controller.pharmacy.PharmacyProductFacade;
import com.salesmanager.shop.utils.ImageFilePath;

/**
 * Related products and products bought together, curated by the pharmacy (storefront plan R2,
 * §11.2 and §11.3). Both lists use the existing PRODUCT_RELATIONSHIP rows, with the type in CODE.
 * Both products belong to the same store; a product is never linked to itself; at most 10 of each
 * type. Shoppers see only published products; the bought-together list passes the promotion guard.
 */
@Component
public class ProductRelationsFacade {

  public static final int MAX_PER_TYPE = 10;

  private final ProductService productService;
  private final ProductRelationshipService relationships;
  private final PharmacyProductFacade pharmacy;
  private final PricingService pricingService;
  private final ImageFilePath imageUtils;

  public ProductRelationsFacade(ProductService productService, ProductRelationshipService relationships,
      PharmacyProductFacade pharmacy, PricingService pricingService, @Qualifier("img") ImageFilePath imageUtils) {
    this.productService = productService;
    this.relationships = relationships;
    this.pharmacy = pharmacy;
    this.pricingService = pricingService;
    this.imageUtils = imageUtils;
  }

  /** RELATED_ITEM or BUNDLED_ITEM; anything else is a bad request. */
  public static ProductRelationshipType type(String value) {
    String name = value == null || value.isBlank() ? "RELATED_ITEM" : value.trim().toUpperCase(Locale.ROOT);
    if (name.equals("RELATED_ITEM")) {
      return ProductRelationshipType.RELATED_ITEM;
    }
    if (name.equals("BUNDLED_ITEM")) {
      return ProductRelationshipType.BUNDLED_ITEM;
    }
    throw new ServiceRuntimeException("400", "type must be RELATED_ITEM or BUNDLED_ITEM");
  }

  /** The shopper's list: published products of the store; bought-together ones must be promotable. */
  @Transactional(readOnly = true)
  public List<ReadableProduct> publicList(Long productId, ProductRelationshipType type, MerchantStore store,
      Language language) {
    Product product = productService.retrieveById(productId, store).orElse(null);
    Date now = new Date();
    if (!ProductVisibility.isPublishedIn(product, store, now)) {
      throw new ResourceNotFoundException("Product id " + productId + " does not exist");
    }
    ReadableProductPopulator populator = new ReadableProductPopulator();
    populator.setPricingService(pricingService);
    populator.setimageUtils(imageUtils);
    List<ReadableProduct> items = new ArrayList<>();
    try {
      for (ProductRelationship relation : rows(store, product, type)) {
        Product related = relation.getRelatedProduct();
        if (ProductVisibility.isPublishedIn(related, store, now)) {
          items.add(populator.populate(related, new ReadableProduct(), store, language));
        }
      }
    } catch (Exception e) {
      throw new ServiceRuntimeException("Could not read the related products", e);
    }
    pharmacy.attach(items);
    if (type == ProductRelationshipType.BUNDLED_ITEM) {
      items.removeIf(item -> !PromotableProducts.isPromotable(item));
    }
    return items;
  }

  /** The product form's list: every linked product of the store, published or not. */
  @Transactional(readOnly = true)
  public List<ReadableProductRelation> staffList(Long productId, ProductRelationshipType type, MerchantStore store,
      Language language) {
    Product product = own(productId, store);
    Date now = new Date();
    List<ReadableProductRelation> list = new ArrayList<>();
    for (ProductRelationship relation : rows(store, product, type)) {
      Product related = relation.getRelatedProduct();
      if (related != null && related.getMerchantStore() != null
          && store.getId().equals(related.getMerchantStore().getId())) {
        list.add(new ReadableProductRelation(related.getId(), related.getSku(), name(related, language),
            ProductVisibility.isPublishedIn(related, store, now)));
      }
    }
    return list;
  }

  @Transactional
  public void add(Long productId, Long relatedId, ProductRelationshipType type, MerchantStore store) {
    Product product = own(productId, store);
    Product related = own(relatedId, store);
    if (product.getId().equals(related.getId())) {
      throw new ServiceRuntimeException("400", "A product cannot be linked to itself.");
    }
    List<ProductRelationship> existing = rows(store, product, type);
    if (existing.stream().anyMatch(r -> r.getRelatedProduct() != null
        && related.getId().equals(r.getRelatedProduct().getId()))) {
      throw new ConflictException("These products are already linked.");
    }
    if (existing.size() >= MAX_PER_TYPE) {
      throw new ServiceRuntimeException("400", "A product can have at most " + MAX_PER_TYPE + " of these.");
    }
    ProductRelationship relation = new ProductRelationship();
    relation.setStore(store);
    relation.setProduct(product);
    relation.setRelatedProduct(related);
    relation.setCode(type.name());
    relation.setActive(true);
    try {
      relationships.saveOrUpdate(relation);
    } catch (ServiceException e) {
      throw new ServiceRuntimeException("Could not link the products", e);
    }
  }

  @Transactional
  public void remove(Long productId, Long relatedId, ProductRelationshipType type, MerchantStore store) {
    Product product = own(productId, store);
    ProductRelationship relation = rows(store, product, type).stream()
        .filter(r -> r.getRelatedProduct() != null && relatedId.equals(r.getRelatedProduct().getId()))
        .findFirst()
        .orElseThrow(() -> new ResourceNotFoundException("These products are not linked."));
    // the product cascades to its links: drop the link from it first, or the flush puts it back
    if (product.getRelationships() != null) {
      product.getRelationships().removeIf(r -> relation.getId().equals(r.getId()));
    }
    try {
      relationships.deleteRelationship(relation);
    } catch (ServiceException e) {
      throw new ServiceRuntimeException("Could not unlink the products", e);
    }
  }

  private Product own(Long id, MerchantStore store) {
    Product product = id == null ? null : productService.retrieveById(id, store).orElse(null);
    if (product == null || product.getMerchantStore() == null
        || !store.getId().equals(product.getMerchantStore().getId())) {
      throw new ResourceNotFoundException("Product id " + id + " does not exist");
    }
    return product;
  }

  /**
   * This product's links of one type in this store, hidden related products included (the core's
   * typed read lists published products only, which would let a hidden product be linked twice).
   * Ordered by id, so the list keeps the order the pharmacy added them in.
   */
  private List<ProductRelationship> rows(MerchantStore store, Product product, ProductRelationshipType type) {
    try {
      List<ProductRelationship> all = relationships.listByProduct(product);
      List<ProductRelationship> rows = new ArrayList<>();
      for (ProductRelationship row : all == null ? List.<ProductRelationship>of() : all) {
        if (type.name().equals(row.getCode()) && row.getProduct() != null
            && product.getId().equals(row.getProduct().getId()) && row.getStore() != null
            && store.getId().equals(row.getStore().getId())) {
          rows.add(row);
        }
      }
      rows.sort(java.util.Comparator.comparing(ProductRelationship::getId));
      return rows;
    } catch (ServiceException e) {
      throw new ServiceRuntimeException("Could not read the related products", e);
    }
  }

  private static String name(Product product, Language language) {
    if (product.getDescriptions() == null) {
      return product.getSku();
    }
    return product.getDescriptions().stream()
        .filter(d -> language != null && d.getLanguage() != null && language.getId().equals(d.getLanguage().getId()))
        .map(ProductDescription::getName)
        .findFirst()
        .orElseGet(() -> product.getDescriptions().stream().map(ProductDescription::getName).findFirst()
            .orElse(product.getSku()));
  }
}
