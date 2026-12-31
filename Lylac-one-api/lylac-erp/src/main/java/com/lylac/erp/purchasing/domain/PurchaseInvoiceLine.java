package com.lylac.erp.purchasing.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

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

/**
 * One batch line of a purchase bill. Quantities are in base units (packs are converted on entry);
 * free units come in at no charge and lower the batch's cost per unit (D8).
 */
@Entity
@Table(name = "erp_purchase_invoice_line", schema = "lylac_erp")
public class PurchaseInvoiceLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "invoice_id", nullable = false, updatable = false)
	private PurchaseInvoice invoice;

	@Column(name = "business_id", nullable = false, updatable = false)
	private Integer businessId;

	@Column(name = "line_no", nullable = false)
	private int lineNo;

	@Column(name = "product_id", nullable = false)
	private Long productId;

	@Column(name = "batch_no", nullable = false, length = 40)
	private String batchNo;

	@Column(name = "mfg_date")
	private LocalDate mfgDate;

	@Column(name = "expiry_date", nullable = false)
	private LocalDate expiryDate;

	@Column(name = "mrp", nullable = false, precision = 14, scale = 4)
	private BigDecimal mrp;

	@Column(name = "selling_price", nullable = false, precision = 14, scale = 4)
	private BigDecimal sellingPrice;

	@Column(name = "quantity", nullable = false)
	private int quantity;

	@Column(name = "free_quantity", nullable = false)
	private int freeQuantity;

	/** Price per base unit before discount and tax. */
	@Column(name = "rate", nullable = false, precision = 14, scale = 4)
	private BigDecimal rate;

	@Column(name = "discount_percent", nullable = false, precision = 5, scale = 2)
	private BigDecimal discountPercent = BigDecimal.ZERO;

	@Embedded
	private TaxSnapshot tax;

	/** What one unit (paid or free) costs the pharmacy: the batch cost on receipt. */
	@Column(name = "unit_cost", nullable = false, precision = 14, scale = 4)
	private BigDecimal unitCost = BigDecimal.ZERO;

	/** The GST % the product had on the bill date, when known; the bill's own rate may differ (GST fix plan B1). */
	@Column(name = "product_gst_rate", precision = 5, scale = 2)
	private BigDecimal productGstRate;

	@Column(name = "batch_id")
	private Long batchId;

	@Column(name = "returned_quantity", nullable = false)
	private int returnedQuantity;

	/** The product's base unit when the line was typed; quantities and prices above are in it (units plan). */
	@Column(name = "base_unit", length = 20)
	private String baseUnit;

	/** The unit the line was typed in, and its rate and MRP for one of it, as typed. */
	@Column(name = "bought_unit", length = 20)
	private String boughtUnit;

	@Column(name = "bought_factor")
	private Integer boughtFactor;

	@Column(name = "bought_rate", precision = 14, scale = 4)
	private BigDecimal boughtRate;

	@Column(name = "bought_mrp", precision = 14, scale = 4)
	private BigDecimal boughtMrp;

	public int receivedUnits() { return quantity + freeQuantity; }

	public Long getId() { return id; }
	public PurchaseInvoice getInvoice() { return invoice; }
	void setInvoice(PurchaseInvoice invoice) { this.invoice = invoice; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer businessId) { this.businessId = businessId; }
	public int getLineNo() { return lineNo; }
	void setLineNo(int lineNo) { this.lineNo = lineNo; }
	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public String getBatchNo() { return batchNo; }
	public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
	public LocalDate getMfgDate() { return mfgDate; }
	public void setMfgDate(LocalDate mfgDate) { this.mfgDate = mfgDate; }
	public LocalDate getExpiryDate() { return expiryDate; }
	public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
	public BigDecimal getMrp() { return mrp; }
	public void setMrp(BigDecimal mrp) { this.mrp = mrp; }
	public BigDecimal getSellingPrice() { return sellingPrice; }
	public void setSellingPrice(BigDecimal sellingPrice) { this.sellingPrice = sellingPrice; }
	public int getQuantity() { return quantity; }
	public void setQuantity(int quantity) { this.quantity = quantity; }
	public int getFreeQuantity() { return freeQuantity; }
	public void setFreeQuantity(int freeQuantity) { this.freeQuantity = freeQuantity; }
	public BigDecimal getRate() { return rate; }
	public void setRate(BigDecimal rate) { this.rate = rate; }
	public BigDecimal getDiscountPercent() { return discountPercent; }
	public void setDiscountPercent(BigDecimal discountPercent) { this.discountPercent = discountPercent; }
	public TaxSnapshot getTax() { return tax; }
	public void setTax(TaxSnapshot tax) { this.tax = tax; }
	public BigDecimal getUnitCost() { return unitCost; }
	public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
	public Long getBatchId() { return batchId; }
	public void setBatchId(Long batchId) { this.batchId = batchId; }
	public int getReturnedQuantity() { return returnedQuantity; }
	public void setReturnedQuantity(int returnedQuantity) { this.returnedQuantity = returnedQuantity; }
	public String getBaseUnit() { return baseUnit; }
	public void setBaseUnit(String baseUnit) { this.baseUnit = baseUnit; }
	public String getBoughtUnit() { return boughtUnit; }
	public void setBoughtUnit(String boughtUnit) { this.boughtUnit = boughtUnit; }
	public Integer getBoughtFactor() { return boughtFactor; }
	public void setBoughtFactor(Integer boughtFactor) { this.boughtFactor = boughtFactor; }
	public BigDecimal getBoughtRate() { return boughtRate; }
	public void setBoughtRate(BigDecimal boughtRate) { this.boughtRate = boughtRate; }
	public BigDecimal getBoughtMrp() { return boughtMrp; }
	public void setBoughtMrp(BigDecimal boughtMrp) { this.boughtMrp = boughtMrp; }

	public BigDecimal getProductGstRate() { return productGstRate; }
	public void setProductGstRate(BigDecimal productGstRate) { this.productGstRate = productGstRate; }
}
