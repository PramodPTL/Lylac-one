package com.salesmanager.shop.model.catalog.product.pharmacy;

/** A product's pharmacy details as product reads and the admin API show them (ADR 0021). */
public class ReadablePharmacyProduct extends PharmacyDetails {

	private static final long serialVersionUID = 1L;

	private Long productId;

	public Long getProductId() {
		return productId;
	}

	public void setProductId(Long productId) {
		this.productId = productId;
	}
}
