package com.lylac.erp.catalog.domain;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * ERP data of one store product (a Shopizer Product): its link to the global master (plan V2.1)
 * and stock rules (D8). Kept beside Shopizer's product table, like pharmacy_product (ADR 0021),
 * instead of a new Product column (ADR 0029).
 */
@Entity
@Table(name = "erp_product_profile", schema = "lylac_erp")
public class ProductProfile extends BusinessScopedEntity {

	@Column(name = "product_id", nullable = false, unique = true, updatable = false)
	private Long productId;

	/** The branch (store) that sells this product: Shopizer products belong to one store. */
	@Column(name = "store_id", nullable = false, updatable = false)
	private Integer storeId;

	@Column(name = "global_product_id")
	private Long globalProductId;

	/** Smallest sellable unit, in which all stock is counted (D8), for example TABLET. */
	@Column(name = "base_unit", nullable = false, length = 20)
	private String baseUnit = "UNIT";

	/** Loose (part-pack) sale allowed (D8; some schedules need legal advice). */
	@Column(name = "loose_sale_allowed", nullable = false)
	private boolean looseSaleAllowed;

	/** Available quantity at or below which the product shows as low stock. */
	@Column(name = "reorder_level", nullable = false)
	private int reorderLevel;

	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public Integer getStoreId() { return storeId; }
	public void setStoreId(Integer storeId) { this.storeId = storeId; }
	public Long getGlobalProductId() { return globalProductId; }
	public void setGlobalProductId(Long id) { this.globalProductId = id; }
	public String getBaseUnit() { return baseUnit; }
	public void setBaseUnit(String baseUnit) { this.baseUnit = baseUnit; }
	public boolean isLooseSaleAllowed() { return looseSaleAllowed; }
	public void setLooseSaleAllowed(boolean v) { this.looseSaleAllowed = v; }
	public int getReorderLevel() { return reorderLevel; }
	public void setReorderLevel(int reorderLevel) { this.reorderLevel = reorderLevel; }
}
