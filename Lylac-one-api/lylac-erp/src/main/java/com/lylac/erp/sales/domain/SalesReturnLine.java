package com.lylac.erp.sales.domain;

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
@Table(name = "erp_sales_return_line", schema = "lylac_erp")
public class SalesReturnLine {

	/** What inspection decided: back on sale, kept in quarantine (to return to the supplier), or written off. */
	public static final String RESTOCK = "RESTOCK";
	public static final String QUARANTINE = "QUARANTINE";
	public static final String WRITE_OFF = "WRITE_OFF";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "return_id", nullable = false, updatable = false)
	private SalesReturn salesReturn;

	@Column(name = "business_id", nullable = false, updatable = false)
	private Integer businessId;

	@Column(name = "invoice_line_id", nullable = false, updatable = false)
	private Long invoiceLineId;

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Column(name = "batch_id", nullable = false, updatable = false)
	private Long batchId;

	@Column(name = "quantity", nullable = false, updatable = false)
	private int quantity;

	@Embedded
	private TaxSnapshot tax;

	@Column(name = "cost_value", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal costValue = BigDecimal.ZERO;

	@Column(name = "disposition", length = 12)
	private String disposition;

	public Long getId() { return id; }
	void setSalesReturn(SalesReturn salesReturn) { this.salesReturn = salesReturn; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer businessId) { this.businessId = businessId; }
	public Long getInvoiceLineId() { return invoiceLineId; }
	public void setInvoiceLineId(Long invoiceLineId) { this.invoiceLineId = invoiceLineId; }
	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public Long getBatchId() { return batchId; }
	public void setBatchId(Long batchId) { this.batchId = batchId; }
	public int getQuantity() { return quantity; }
	public void setQuantity(int quantity) { this.quantity = quantity; }
	public TaxSnapshot getTax() { return tax; }
	public void setTax(TaxSnapshot tax) { this.tax = tax; }
	public BigDecimal getCostValue() { return costValue; }
	public void setCostValue(BigDecimal costValue) { this.costValue = costValue; }
	public String getDisposition() { return disposition; }
	public void setDisposition(String disposition) { this.disposition = disposition; }
}
