package com.salesmanager.shop.model.catalog.product.pharmacy;

/** A product's pharmacy details as product reads and the admin API show them (ADR 0021). */
public class ReadablePharmacyProduct extends PharmacyDetails {

	private static final long serialVersionUID = 1L;

	private Long productId;
	/** False when the product has no saved details yet, so the admin can flag it (ADR 0021). */
	private boolean saved;
	/** The name of the product's tax class in force today, when it has one. */
	private String taxClassName;

	public Long getProductId() {
		return productId;
	}

	public void setProductId(Long productId) {
		this.productId = productId;
	}

	public boolean isSaved() {
		return saved;
	}

	public void setSaved(boolean saved) {
		this.saved = saved;
	}

	public String getTaxClassName() {
		return taxClassName;
	}

	public void setTaxClassName(String taxClassName) {
		this.taxClassName = taxClassName;
	}
}
