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

/** One batch line of a sales invoice. Prices include GST (retail prices are MRP-inclusive). */
@Entity
@Table(name = "erp_sales_invoice_line", schema = "lylac_erp")
public class SalesInvoiceLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "invoice_id", nullable = false, updatable = false)
	private SalesInvoice invoice;

	@Column(name = "business_id", nullable = false, updatable = false)
	private Integer businessId;

	@Column(name = "line_no", nullable = false, updatable = false)
	private int lineNo;

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Column(name = "product_name", length = 200, updatable = false)
	private String productName;

	@Column(name = "batch_id", nullable = false, updatable = false)
	private Long batchId;

	@Column(name = "batch_no", length = 40, updatable = false)
	private String batchNo;

	@Column(name = "expiry_date", updatable = false)
	private java.time.LocalDate expiryDate;

	@Column(name = "drug_schedule", length = 10, updatable = false)
	private String drugSchedule;

	@Column(name = "quantity", nullable = false, updatable = false)
	private int quantity;

	@Column(name = "mrp", nullable = false, precision = 14, scale = 4, updatable = false)
	private BigDecimal mrp;

	/** Price per unit before discount, GST included. */
	@Column(name = "unit_price", nullable = false, precision = 14, scale = 4, updatable = false)
	private BigDecimal unitPrice;

	@Column(name = "discount_percent", nullable = false, precision = 5, scale = 2, updatable = false)
	private BigDecimal discountPercent = BigDecimal.ZERO;

	/** An online order's offer discount on the line, in rupees (storefront plan R3, V31); zero otherwise. */
	@Column(name = "discount_amount", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal discountAmount = BigDecimal.ZERO;

	@Embedded
	private TaxSnapshot tax;

	/** What the units cost the pharmacy (batch cost × quantity): the cost of goods sold. */
	@Column(name = "cost_value", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal costValue = BigDecimal.ZERO;

	@Column(name = "returned_quantity", nullable = false)
	private int returnedQuantity;

	public Long getId() { return id; }
	public SalesInvoice getInvoice() { return invoice; }
	void setInvoice(SalesInvoice invoice) { this.invoice = invoice; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer businessId) { this.businessId = businessId; }
	public int getLineNo() { return lineNo; }
	void setLineNo(int lineNo) { this.lineNo = lineNo; }
	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public String getProductName() { return productName; }
	public void setProductName(String productName) { this.productName = productName; }
	public Long getBatchId() { return batchId; }
	public void setBatchId(Long batchId) { this.batchId = batchId; }
	public String getBatchNo() { return batchNo; }
	public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
	public java.time.LocalDate getExpiryDate() { return expiryDate; }
	public void setExpiryDate(java.time.LocalDate expiryDate) { this.expiryDate = expiryDate; }
	public String getDrugSchedule() { return drugSchedule; }
	public void setDrugSchedule(String drugSchedule) { this.drugSchedule = drugSchedule; }
	public int getQuantity() { return quantity; }
	public void setQuantity(int quantity) { this.quantity = quantity; }
	public BigDecimal getMrp() { return mrp; }
	public void setMrp(BigDecimal mrp) { this.mrp = mrp; }
	public BigDecimal getUnitPrice() { return unitPrice; }
	public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
	public BigDecimal getDiscountPercent() { return discountPercent; }
	public void setDiscountPercent(BigDecimal discountPercent) { this.discountPercent = discountPercent; }
	public BigDecimal getDiscountAmount() { return discountAmount; }
	public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
	public TaxSnapshot getTax() { return tax; }
	public void setTax(TaxSnapshot tax) { this.tax = tax; }
	public BigDecimal getCostValue() { return costValue; }
	public void setCostValue(BigDecimal costValue) { this.costValue = costValue; }
	public int getReturnedQuantity() { return returnedQuantity; }
	public void setReturnedQuantity(int returnedQuantity) { this.returnedQuantity = returnedQuantity; }
}
