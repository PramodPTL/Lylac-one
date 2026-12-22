package com.lylac.erp.numbering.domain;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Next number of one document type in one branch and financial year (plan V1.8, decision D28).
 * Allocated under a row lock inside the caller's transaction, so numbers have no gaps unless the
 * caller's own transaction rolls back.
 */
@Entity
@Table(name = "erp_number_series", schema = "lylac_erp")
public class NumberSeries extends BranchScopedEntity {

	@Column(name = "document_type", nullable = false, length = 30)
	private String documentType;

	@Column(name = "financial_year", nullable = false, length = 10)
	private String financialYear;

	@Column(name = "prefix", nullable = false, length = 40)
	private String prefix;

	@Column(name = "next_value", nullable = false)
	private long nextValue = 1;

	public String getDocumentType() { return documentType; }
	public void setDocumentType(String documentType) { this.documentType = documentType; }
	public String getFinancialYear() { return financialYear; }
	public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
	public String getPrefix() { return prefix; }
	public void setPrefix(String prefix) { this.prefix = prefix; }
	public long getNextValue() { return nextValue; }

	public long take() {
		return nextValue++;
	}
}
