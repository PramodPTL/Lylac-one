package com.salesmanager.shop.model.catalog.product;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class ReadableProductPriceFull extends ReadableProductPrice {

  /**
   * 
   */
  private static final long serialVersionUID = 1L;
  
  /* The stored values, as an edit of this price must send them back (dates are yyyy-MM-dd). */
  private BigDecimal price;
  private BigDecimal discountedPrice;
  private String discountStartDate;
  private String discountEndDate;
  private Long inventoryId;

  public BigDecimal getPrice() {
    return price;
  }

  public void setPrice(BigDecimal price) {
    this.price = price;
  }

  public BigDecimal getDiscountedPrice() {
    return discountedPrice;
  }

  public void setDiscountedPrice(BigDecimal discountedPrice) {
    this.discountedPrice = discountedPrice;
  }

  public String getDiscountStartDate() {
    return discountStartDate;
  }

  public void setDiscountStartDate(String discountStartDate) {
    this.discountStartDate = discountStartDate;
  }

  public String getDiscountEndDate() {
    return discountEndDate;
  }

  public void setDiscountEndDate(String discountEndDate) {
    this.discountEndDate = discountEndDate;
  }

  public Long getInventoryId() {
    return inventoryId;
  }

  public void setInventoryId(Long inventoryId) {
    this.inventoryId = inventoryId;
  }

  private List<ProductPriceDescription> descriptions = new ArrayList<ProductPriceDescription>();

  public List<ProductPriceDescription> getDescriptions() {
    return descriptions;
  }

  public void setDescriptions(List<ProductPriceDescription> descriptions) {
    this.descriptions = descriptions;
  }



}
