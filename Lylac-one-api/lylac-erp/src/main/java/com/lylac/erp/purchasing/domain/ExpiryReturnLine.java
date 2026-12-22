package com.lylac.erp.purchasing.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One expired batch on an expiry return, at its cost. */
@Entity
@Table(name = "erp_expiry_return_line", schema = "lylac_erp")
public class ExpiryReturnLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "return_id", nullable = false, updatable = false)
	private ExpiryReturn expiryReturn;

	@Column(name = "business_id", nullable = false, updatable = false)
	private Integer businessId;

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Column(name = "batch_id", nullable = false, updatable = false)
	private Long batchId;

	@Column(name = "batch_no", length = 40, updatable = false)
	private String batchNo;

	@Column(name = "quantity", nullable = false, updatable = false)
	private int quantity;

	@Column(name = "unit_cost", nullable = false, precision = 14, scale = 4, updatable = false)
	private BigDecimal unitCost;

	@Column(name = "cost_value", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal costValue;

	public Long getId() { return id; }
	public ExpiryReturn getExpiryReturn() { return expiryReturn; }
	void setExpiryReturn(ExpiryReturn r) { this.expiryReturn = r; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer v) { this.businessId = v; }
	public Long getProductId() { return productId; }
	public void setProductId(Long v) { this.productId = v; }
	public Long getBatchId() { return batchId; }
	public void setBatchId(Long v) { this.batchId = v; }
	public String getBatchNo() { return batchNo; }
	public void setBatchNo(String v) { this.batchNo = v; }
	public int getQuantity() { return quantity; }
	public void setQuantity(int v) { this.quantity = v; }
	public BigDecimal getUnitCost() { return unitCost; }
	public void setUnitCost(BigDecimal v) { this.unitCost = v; }
	public BigDecimal getCostValue() { return costValue; }
	public void setCostValue(BigDecimal v) { this.costValue = v; }
}
