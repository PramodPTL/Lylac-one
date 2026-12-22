package com.lylac.erp.accounting.domain;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * One set of books (plan V3.1, D24): one per pharmacy business, with the branch on each journal
 * line. The platform's own book (phase 11) uses business id 0.
 */
@Entity
@Table(name = "erp_accounting_book", schema = "lylac_erp")
public class AccountingBook extends BusinessScopedEntity {

	public static final String PHARMACY = "PHARMACY";
	public static final String PLATFORM = "PLATFORM";

	@Column(name = "owner_type", nullable = false, length = 20, updatable = false)
	private String ownerType = PHARMACY;

	@Column(name = "currency", nullable = false, length = 3)
	private String currency = "INR";

	/** The chart template the book was created from (D22): REGULAR or COMPOSITION. */
	@Column(name = "chart_template", nullable = false, length = 20)
	private String chartTemplate;

	public String getOwnerType() { return ownerType; }
	public void setOwnerType(String ownerType) { this.ownerType = ownerType; }
	public String getCurrency() { return currency; }
	public void setCurrency(String currency) { this.currency = currency; }
	public String getChartTemplate() { return chartTemplate; }
	public void setChartTemplate(String chartTemplate) { this.chartTemplate = chartTemplate; }
}
