package com.lylac.erp.inventory.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * One batch of one product in one branch (plan V2.4). Prices are per base unit. Selling price never
 * exceeds MRP (D8). A batch with unknown expiry (a v1 opening batch) is flagged for the pharmacy to
 * complete; FEFO picks it after every dated batch.
 */
@Entity
@Table(name = "erp_inventory_batch", schema = "lylac_erp")
public class InventoryBatch extends BranchScopedEntity {

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Column(name = "batch_no", nullable = false, length = 40)
	private String batchNo;

	@Column(name = "mfg_date")
	private LocalDate mfgDate;

	@Column(name = "expiry_date")
	private LocalDate expiryDate;

	@Column(name = "purchase_cost", nullable = false, precision = 14, scale = 4)
	private BigDecimal purchaseCost = BigDecimal.ZERO;

	@Column(name = "selling_price", nullable = false, precision = 14, scale = 4)
	private BigDecimal sellingPrice = BigDecimal.ZERO;

	@Column(name = "mrp", nullable = false, precision = 14, scale = 4)
	private BigDecimal mrp = BigDecimal.ZERO;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private BatchStatus status = BatchStatus.ACTIVE;

	/** True for a v1 opening batch whose batch number, expiry or cost the pharmacy has not filled in yet. */
	@Column(name = "details_incomplete", nullable = false)
	private boolean detailsIncomplete;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public String getBatchNo() { return batchNo; }
	public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
	public LocalDate getMfgDate() { return mfgDate; }
	public void setMfgDate(LocalDate mfgDate) { this.mfgDate = mfgDate; }
	public LocalDate getExpiryDate() { return expiryDate; }
	public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
	public BigDecimal getPurchaseCost() { return purchaseCost; }
	public void setPurchaseCost(BigDecimal v) { this.purchaseCost = v; }
	public BigDecimal getSellingPrice() { return sellingPrice; }
	public void setSellingPrice(BigDecimal v) { this.sellingPrice = v; }
	public BigDecimal getMrp() { return mrp; }
	public void setMrp(BigDecimal mrp) { this.mrp = mrp; }
	public BatchStatus getStatus() { return status; }
	public void setStatus(BatchStatus status) { this.status = status; }
	public boolean isDetailsIncomplete() { return detailsIncomplete; }
	public void setDetailsIncomplete(boolean v) { this.detailsIncomplete = v; }

	public boolean isExpiredOn(LocalDate day) {
		return expiryDate != null && expiryDate.isBefore(day);
	}

	/** Sellable: active and not expired (baseline 13.6). */
	public boolean isSellableOn(LocalDate day) {
		return status == BatchStatus.ACTIVE && !isExpiredOn(day);
	}
}
