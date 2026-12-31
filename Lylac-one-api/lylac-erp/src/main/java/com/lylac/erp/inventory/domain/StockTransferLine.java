package com.lylac.erp.inventory.domain;

import java.math.BigDecimal;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One batch's units on a stock transfer, at the batch's cost, with the tax the transfer carries. */
@Entity
@Table(name = "erp_stock_transfer_line", schema = "lylac_erp")
public class StockTransferLine extends BusinessScopedEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "transfer_id", nullable = false, updatable = false)
	private StockTransfer transfer;

	@Column(name = "line_no", nullable = false, updatable = false)
	private int lineNo;

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Column(name = "batch_id", nullable = false, updatable = false)
	private Long batchId;

	@Column(name = "to_batch_id")
	private Long toBatchId;

	@Column(name = "quantity", nullable = false, updatable = false)
	private int quantity;

	@Column(name = "unit_cost", nullable = false, precision = 14, scale = 4, updatable = false)
	private BigDecimal unitCost;

	@Column(name = "hsn_code", length = 8, updatable = false)
	private String hsnCode;

	@Column(name = "taxable_value", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal taxableValue;

	@Column(name = "gst_rate", nullable = false, precision = 5, scale = 2, updatable = false)
	private BigDecimal gstRate;

	@Column(name = "cgst", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal cgst;

	@Column(name = "sgst", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal sgst;

	@Column(name = "igst", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal igst;

	@Column(name = "cess", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal cess;

	@Column(name = "tax_category", nullable = false, length = 12, updatable = false)
	private String taxCategory;

	public StockTransfer getTransfer() { return transfer; }
	void setTransfer(StockTransfer transfer) { this.transfer = transfer; }
	public int getLineNo() { return lineNo; }
	public void setLineNo(int lineNo) { this.lineNo = lineNo; }
	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public Long getBatchId() { return batchId; }
	public void setBatchId(Long batchId) { this.batchId = batchId; }
	public Long getToBatchId() { return toBatchId; }
	public void setToBatchId(Long toBatchId) { this.toBatchId = toBatchId; }
	public int getQuantity() { return quantity; }
	public void setQuantity(int quantity) { this.quantity = quantity; }
	public BigDecimal getUnitCost() { return unitCost; }
	public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
	public String getHsnCode() { return hsnCode; }
	public void setHsnCode(String hsnCode) { this.hsnCode = hsnCode; }
	public BigDecimal getTaxableValue() { return taxableValue; }
	public void setTaxableValue(BigDecimal taxableValue) { this.taxableValue = taxableValue; }
	public BigDecimal getGstRate() { return gstRate; }
	public void setGstRate(BigDecimal gstRate) { this.gstRate = gstRate; }
	public BigDecimal getCgst() { return cgst; }
	public void setCgst(BigDecimal cgst) { this.cgst = cgst; }
	public BigDecimal getSgst() { return sgst; }
	public void setSgst(BigDecimal sgst) { this.sgst = sgst; }
	public BigDecimal getIgst() { return igst; }
	public void setIgst(BigDecimal igst) { this.igst = igst; }
	public BigDecimal getCess() { return cess; }
	public void setCess(BigDecimal cess) { this.cess = cess; }
	public String getTaxCategory() { return taxCategory; }
	public void setTaxCategory(String taxCategory) { this.taxCategory = taxCategory; }
}
