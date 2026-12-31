package com.lylac.erp.gst.domain;

import java.time.LocalDate;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * The tax class a business's product belongs to, with its HSN code, from a date (GST fix plan phase 2). The
 * pharmacy chooses it; a new class ends the previous one the day before.
 */
@Entity
@Table(name = "erp_product_tax_class", schema = "lylac_erp")
public class ProductTaxClass extends BusinessScopedEntity {

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Column(name = "tax_class_id", nullable = false, updatable = false)
	private Long taxClassId;

	@Column(name = "hsn_code", length = 8, updatable = false)
	private String hsnCode;

	@Column(name = "effective_from", nullable = false, updatable = false)
	private LocalDate effectiveFrom;

	@Column(name = "effective_to")
	private LocalDate effectiveTo;

	@Column(name = "assigned_by", updatable = false)
	private Long assignedBy;

	public boolean appliesOn(LocalDate day) {
		return !day.isBefore(effectiveFrom) && (effectiveTo == null || !day.isAfter(effectiveTo));
	}

	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public Long getTaxClassId() { return taxClassId; }
	public void setTaxClassId(Long taxClassId) { this.taxClassId = taxClassId; }
	public String getHsnCode() { return hsnCode; }
	public void setHsnCode(String hsnCode) { this.hsnCode = hsnCode; }
	public LocalDate getEffectiveFrom() { return effectiveFrom; }
	public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
	public LocalDate getEffectiveTo() { return effectiveTo; }
	public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
	public Long getAssignedBy() { return assignedBy; }
	public void setAssignedBy(Long assignedBy) { this.assignedBy = assignedBy; }
}
