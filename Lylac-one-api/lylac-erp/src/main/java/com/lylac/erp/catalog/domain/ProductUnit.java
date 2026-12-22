package com.lylac.erp.catalog.domain;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A pack unit of a product and its size in base units (plan V2.3, D8): for example STRIP = 10
 * tablets, BOX = 100 tablets. The base unit itself has factor 1. Conversions between any two units
 * go through the base unit, so box to strip to tablet needs no separate conversion table.
 */
@Entity
@Table(name = "erp_product_unit", schema = "lylac_erp")
public class ProductUnit extends BusinessScopedEntity {

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Column(name = "unit_code", nullable = false, length = 20)
	private String unitCode;

	@Column(name = "factor", nullable = false)
	private int factor;

	@Column(name = "barcode", length = 40)
	private String barcode;

	@Column(name = "sellable", nullable = false)
	private boolean sellable = true;

	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public String getUnitCode() { return unitCode; }
	public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
	public int getFactor() { return factor; }
	public void setFactor(int factor) { this.factor = factor; }
	public String getBarcode() { return barcode; }
	public void setBarcode(String barcode) { this.barcode = barcode; }
	public boolean isSellable() { return sellable; }
	public void setSellable(boolean sellable) { this.sellable = sellable; }
}
