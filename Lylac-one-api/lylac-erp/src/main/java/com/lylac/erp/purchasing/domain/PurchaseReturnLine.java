package com.lylac.erp.purchasing.domain;

import java.math.BigDecimal;

import com.lylac.erp.gst.domain.TaxSnapshot;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "erp_purchase_return_line", schema = "lylac_erp")
public class PurchaseReturnLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "return_id", nullable = false, updatable = false)
	private PurchaseReturn purchaseReturn;

	@Column(name = "business_id", nullable = false, updatable = false)
	private Integer businessId;

	@Column(name = "invoice_line_id", nullable = false, updatable = false)
	private Long invoiceLineId;

	@Column(name = "batch_id", nullable = false, updatable = false)
	private Long batchId;

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Column(name = "quantity", nullable = false, updatable = false)
	private int quantity;

	/** The cost of the units sent back, at the line's cost per unit. */
	@Column(name = "cost_value", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal costValue;

	@Embedded
	private TaxSnapshot tax;

	public Long getId() { return id; }
	void setPurchaseReturn(PurchaseReturn purchaseReturn) { this.purchaseReturn = purchaseReturn; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer businessId) { this.businessId = businessId; }
	public Long getInvoiceLineId() { return invoiceLineId; }
	public void setInvoiceLineId(Long invoiceLineId) { this.invoiceLineId = invoiceLineId; }
	public Long getBatchId() { return batchId; }
	public void setBatchId(Long batchId) { this.batchId = batchId; }
	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public int getQuantity() { return quantity; }
	public void setQuantity(int quantity) { this.quantity = quantity; }
	public BigDecimal getCostValue() { return costValue; }
	public void setCostValue(BigDecimal costValue) { this.costValue = costValue; }
	public TaxSnapshot getTax() { return tax; }
	public void setTax(TaxSnapshot tax) { this.tax = tax; }
}
