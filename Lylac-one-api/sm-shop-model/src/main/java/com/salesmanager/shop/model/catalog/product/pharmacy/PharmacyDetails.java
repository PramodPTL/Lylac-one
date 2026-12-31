package com.salesmanager.shop.model.catalog.product.pharmacy;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * A product's pharmacy details (ADR 0021): whether a prescription is needed, the drug schedule,
 * the composition and the tax codes.
 */
public abstract class PharmacyDetails implements Serializable {

	private static final long serialVersionUID = 1L;

	private boolean prescriptionRequired;
	private String drugSchedule;
	private String composition;
	private String hsnCode;
	private BigDecimal gstRate;
	/** For a pharmacy on the ERP: the product's tax class (GST fix plan phase 2), which decides its rate. */
	private Long taxClassId;

	public boolean isPrescriptionRequired() {
		return prescriptionRequired;
	}

	public void setPrescriptionRequired(boolean prescriptionRequired) {
		this.prescriptionRequired = prescriptionRequired;
	}

	public String getDrugSchedule() {
		return drugSchedule;
	}

	public void setDrugSchedule(String drugSchedule) {
		this.drugSchedule = drugSchedule;
	}

	public String getComposition() {
		return composition;
	}

	public void setComposition(String composition) {
		this.composition = composition;
	}

	public String getHsnCode() {
		return hsnCode;
	}

	public void setHsnCode(String hsnCode) {
		this.hsnCode = hsnCode;
	}

	public BigDecimal getGstRate() {
		return gstRate;
	}

	public void setGstRate(BigDecimal gstRate) {
		this.gstRate = gstRate;
	}

	public Long getTaxClassId() {
		return taxClassId;
	}

	public void setTaxClassId(Long taxClassId) {
		this.taxClassId = taxClassId;
	}
}
