package com.lylac.erp.organisation.domain;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * ERP settings of one pharmacy business (plan V1.2). One row per business; the row's existence
 * means the business has activated the ERP.
 */
@Entity
@Table(name = "erp_business_settings", schema = "lylac_erp")
public class BusinessSettings extends BusinessScopedEntity {

	@Column(name = "legal_name", nullable = false, length = 200)
	private String legalName;

	/** Month the financial year starts in; 4 (April) by default in India. */
	@Column(name = "fy_start_month", nullable = false)
	private int financialYearStartMonth = 4;

	@Enumerated(EnumType.STRING)
	@Column(name = "gst_scheme", nullable = false, length = 20)
	private GstScheme gstScheme = GstScheme.REGULAR;

	@Column(name = "gstin", length = 15)
	private String gstin;

	/** Two-digit GST state code of the business's registration (for example 08 for Rajasthan). */
	@Column(name = "state_code", length = 2)
	private String stateCode;

	@Column(name = "currency", nullable = false, length = 3)
	private String currency = "INR";

	/**
	 * True once the business's v1 stock was moved into batches (plan V2.7). From then on ERP
	 * inventory is the only stock: online orders reserve, POS sells, and the v1 quantity is a
	 * read-only projection of it. Never both at once (baseline 13.1).
	 */
	@Column(name = "erp_inventory_active", nullable = false)
	private boolean erpInventoryActive;

	/**
	 * Refuse prescription-only medicines without prescription details. Off by default: the owner
	 * chose on 2026-12-22 to keep them orderable until legal advice arrives (decision D18).
	 */
	@Column(name = "prescription_enforced", nullable = false)
	private boolean prescriptionEnforced;

	/** Sales on credit to customer accounts (baseline 5.7: disabled by default). */
	@Column(name = "credit_sales_enabled", nullable = false)
	private boolean creditSalesEnabled;

	/** Largest discount, in percent of the line value, a cashier may give without approval. */
	@Column(name = "max_discount_percent", nullable = false)
	private int maxDiscountPercent = 10;

	/** Days before expiry at which a batch shows as near expiry (plan V8.1). */
	@Column(name = "expiry_alert_days", nullable = false)
	private int expiryAlertDays = 90;

	/** Count variance, in base units, above which a stock count needs a manager (plan V2.10). */
	@Column(name = "count_variance_limit", nullable = false)
	private int countVarianceLimit = 50;

	/**
	 * Refuse products with no tax class (GST fix plan phase 2, ADR 0054). Off: unclassified products sell with a
	 * warning, by their own rate. The owner chose on 2026-12-30 to keep it off; nothing switches it on yet.
	 */
	@Column(name = "gst_strict", nullable = false)
	private boolean gstStrict;

	public static final String DELIVERY_SAME_AS_GOODS = "SAME_AS_GOODS";
	public static final String DELIVERY_SEPARATE_SERVICE = "SEPARATE_SERVICE";

	/**
	 * How GST applies to an online order's delivery charge (GST fix plan S4): SAME_AS_GOODS (the pharmacy bills
	 * delivery with the medicines, at their rate) or SEPARATE_SERVICE (18%). No default: a chartered accountant
	 * picks one. While it is null the charge stays off the invoice, as before, and the GST page warns.
	 */
	@Column(name = "delivery_gst_treatment", length = 20)
	private String deliveryGstTreatment;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public String getLegalName() { return legalName; }
	public void setLegalName(String legalName) { this.legalName = legalName; }
	public int getFinancialYearStartMonth() { return financialYearStartMonth; }
	public void setFinancialYearStartMonth(int m) { this.financialYearStartMonth = m; }
	public GstScheme getGstScheme() { return gstScheme; }
	public void setGstScheme(GstScheme gstScheme) { this.gstScheme = gstScheme; }
	public String getGstin() { return gstin; }
	public void setGstin(String gstin) { this.gstin = gstin; }
	public String getStateCode() { return stateCode; }
	public void setStateCode(String stateCode) { this.stateCode = stateCode; }
	public String getCurrency() { return currency; }
	public boolean isErpInventoryActive() { return erpInventoryActive; }
	public void setErpInventoryActive(boolean v) { this.erpInventoryActive = v; }
	public boolean isPrescriptionEnforced() { return prescriptionEnforced; }
	public void setPrescriptionEnforced(boolean v) { this.prescriptionEnforced = v; }
	public boolean isCreditSalesEnabled() { return creditSalesEnabled; }
	public void setCreditSalesEnabled(boolean v) { this.creditSalesEnabled = v; }
	public int getMaxDiscountPercent() { return maxDiscountPercent; }
	public void setMaxDiscountPercent(int v) { this.maxDiscountPercent = v; }
	public int getExpiryAlertDays() { return expiryAlertDays; }
	public void setExpiryAlertDays(int v) { this.expiryAlertDays = v; }
	public int getCountVarianceLimit() { return countVarianceLimit; }
	public void setCountVarianceLimit(int v) { this.countVarianceLimit = v; }
	public boolean isGstStrict() { return gstStrict; }
	public String getDeliveryGstTreatment() { return deliveryGstTreatment; }
	public void setDeliveryGstTreatment(String deliveryGstTreatment) { this.deliveryGstTreatment = deliveryGstTreatment; }
	public long getVersion() { return version; }
}
