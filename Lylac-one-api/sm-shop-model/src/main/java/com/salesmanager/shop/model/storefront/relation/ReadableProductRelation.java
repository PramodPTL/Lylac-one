package com.salesmanager.shop.model.storefront.relation;

import java.io.Serializable;

/**
 * One product a pharmacy linked to another, as its product form lists it (storefront plan R2):
 * the related product's id, SKU, name and whether shoppers can see it now.
 */
public class ReadableProductRelation implements Serializable {

  private static final long serialVersionUID = 1L;

  private Long id;
  private String sku;
  private String name;
  private boolean published;

  public ReadableProductRelation() {}

  public ReadableProductRelation(Long id, String sku, String name, boolean published) {
    this.id = id;
    this.sku = sku;
    this.name = name;
    this.published = published;
  }

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getSku() { return sku; }
  public void setSku(String sku) { this.sku = sku; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public boolean isPublished() { return published; }
  public void setPublished(boolean published) { this.published = published; }
}
