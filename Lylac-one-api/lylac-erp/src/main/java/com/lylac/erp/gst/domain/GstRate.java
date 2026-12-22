package com.lylac.erp.gst.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A GST rate for an HSN code from a date (plan V4.2). Kept per business, seeded from the rates the
 * pharmacy already entered on its products; a new rate closes the previous one the day before.
 */
@Entity
@Table(name = "erp_gst_rate", schema = "lylac_erp")
public class GstRate extends BusinessScopedEntity {

	@Column(name = "hsn_code", nullable = false, length = 8, updatable = false)
	private String hsnCode;

	@Column(name = "rate", nullable = false, precision = 5, scale = 2, updatable = false)
	private BigDecimal rate;

	@Column(name = "cess_rate", nullable = false, precision = 5, scale = 2, updatable = false)
	private BigDecimal cessRate = BigDecimal.ZERO;

	/** TAXABLE, NIL or EXEMPT. */
	@Column(name = "tax_category", nullable = false, length = 12, updatable = false)
	private String category = "TAXABLE";

	@Column(name = "effective_from", nullable = false, updatable = false)
	private LocalDate effectiveFrom;

	@Column(name = "effective_to")
	private LocalDate effectiveTo;

	@Column(name = "note", length = 200)
	private String note;

	public boolean appliesOn(LocalDate day) {
		return !day.isBefore(effectiveFrom) && (effectiveTo == null || !day.isAfter(effectiveTo));
	}

	public String getHsnCode() { return hsnCode; }
	public void setHsnCode(String hsnCode) { this.hsnCode = hsnCode; }
	public BigDecimal getRate() { return rate; }
	public void setRate(BigDecimal rate) { this.rate = rate; }
	public BigDecimal getCessRate() { return cessRate; }
	public void setCessRate(BigDecimal cessRate) { this.cessRate = cessRate; }
	public String getCategory() { return category; }
	public void setCategory(String category) { this.category = category; }
	public LocalDate getEffectiveFrom() { return effectiveFrom; }
	public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
	public LocalDate getEffectiveTo() { return effectiveTo; }
	public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
}
