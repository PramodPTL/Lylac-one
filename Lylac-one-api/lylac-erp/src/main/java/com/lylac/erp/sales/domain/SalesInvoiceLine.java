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

	/** The product's base unit when sold; {@code quantity} counts it. Empty on lines saved before units were recorded. */
	@Column(name = "base_unit", length = 20, updatable = false)
	private String baseUnit;

	/** The unit the customer bought this line in (STRIP), and the base units in one of it (units plan, phase 4). */
	@Column(name = "sold_unit", length = 20, updatable = false)
	private String soldUnit;

	@Column(name = "sold_factor", updatable = false)
	private Integer soldFactor;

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
	public String getBaseUnit() { return baseUnit; }
	public void setBaseUnit(String baseUnit) { this.baseUnit = baseUnit; }
	public String getSoldUnit() { return soldUnit; }
	public void setSoldUnit(String soldUnit) { this.soldUnit = soldUnit; }
	public Integer getSoldFactor() { return soldFactor; }
	public void setSoldFactor(Integer soldFactor) { this.soldFactor = soldFactor; }

	/**
	 * The quantity as the customer bought it: "2 STRIP" for 24 tablets sold as strips, "5 TABLET" for loose ones, the
	 * number alone when no unit was recorded.
	 */
	public String quantityText() {
		return quantityText(quantity);
	}

	/** Part of this line, such as the tablets returned from it: in its pack when whole packs, else in base units. */
	public String quantityText(int part) {
		if (soldUnit != null && soldFactor != null && soldFactor > 1 && part % soldFactor == 0) {
			return (part / soldFactor) + " " + soldUnit;
		}
		return baseUnit == null ? String.valueOf(part) : part + " " + baseUnit;
	}

	/** The MRP of the unit on the bill: a strip's MRP for a line sold in strips, else the base unit's. */
	public BigDecimal unitMrp() {
		if (mrp == null) {
			return null;
		}
		int factor = soldUnit != null && soldFactor != null && soldFactor > 1 && quantity % soldFactor == 0 ? soldFactor : 1;
		return mrp.multiply(BigDecimal.valueOf(factor)).setScale(2, java.math.RoundingMode.HALF_UP);
	}

	/** The unit {@link #unitMrp()} is for. */
	public String mrpUnit() {
		boolean pack = soldUnit != null && soldFactor != null && soldFactor > 1 && quantity % soldFactor == 0;
		return pack ? soldUnit : baseUnit;
	}
}
