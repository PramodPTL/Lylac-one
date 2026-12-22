package com.lylac.erp.accounting.domain;

import java.time.Instant;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** A month of a financial year (plan V3.4). Nothing posts into a closed period. */
@Entity
@Table(name = "erp_accounting_period", schema = "lylac_erp")
public class AccountingPeriod extends BusinessScopedEntity {

	public static final String OPEN = "OPEN";
	public static final String CLOSED = "CLOSED";

	@Column(name = "book_id", nullable = false, updatable = false)
	private Long bookId;

	/** Financial year label, for example "2026-27". */
	@Column(name = "financial_year", nullable = false, length = 9, updatable = false)
	private String financialYear;

	@Column(name = "start_date", nullable = false, updatable = false)
	private LocalDate startDate;

	@Column(name = "end_date", nullable = false, updatable = false)
	private LocalDate endDate;

	@Column(name = "status", nullable = false, length = 10)
	private String status = OPEN;

	@Column(name = "closed_by")
	private Long closedBy;

	@Column(name = "closed_at")
	private Instant closedAt;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public boolean isOpen() { return OPEN.equals(status); }
	public boolean contains(LocalDate day) { return !day.isBefore(startDate) && !day.isAfter(endDate); }

	public Long getBookId() { return bookId; }
	public void setBookId(Long bookId) { this.bookId = bookId; }
	public String getFinancialYear() { return financialYear; }
	public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
	public LocalDate getStartDate() { return startDate; }
	public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
	public LocalDate getEndDate() { return endDate; }
	public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public Long getClosedBy() { return closedBy; }
	public void setClosedBy(Long closedBy) { this.closedBy = closedBy; }
	public Instant getClosedAt() { return closedAt; }
	public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
}
