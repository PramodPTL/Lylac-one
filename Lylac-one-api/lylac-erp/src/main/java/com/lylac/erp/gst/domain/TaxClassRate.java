package com.lylac.erp.gst.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * A tax class's rate from a date (GST fix plan phase 2). A rate not yet in force can be corrected; one already in
 * force can only be ended, and a new rate starts after it. Issued documents keep their own snapshot either way.
 */
@Entity
@Table(name = "erp_tax_class_rate", schema = "lylac_erp")
public class TaxClassRate {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "tax_class_id", nullable = false, updatable = false)
	private Long taxClassId;

	@Column(name = "rate", nullable = false, precision = 5, scale = 2)
	private BigDecimal rate;

	@Column(name = "cess_rate", nullable = false, precision = 5, scale = 2)
	private BigDecimal cessRate = BigDecimal.ZERO;

	/** TAXABLE, NIL or EXEMPT. */
	@Column(name = "tax_category", nullable = false, length = 12)
	private String category = "TAXABLE";

	@Column(name = "effective_from", nullable = false)
	private LocalDate effectiveFrom;

	@Column(name = "effective_to")
	private LocalDate effectiveTo;

	@Column(name = "note", length = 200)
	private String note;

	@PrePersist
	void onCreate() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	public boolean appliesOn(LocalDate day) {
		return !day.isBefore(effectiveFrom) && (effectiveTo == null || !day.isAfter(effectiveTo));
	}

	public Long getId() { return id; }
	public Long getTaxClassId() { return taxClassId; }
	public void setTaxClassId(Long taxClassId) { this.taxClassId = taxClassId; }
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
