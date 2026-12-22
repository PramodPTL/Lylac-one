package com.lylac.erp.payments.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** An expense that repeats every month on the same day, such as rent (plan V7.5); a daily job records each one once. */
@Entity
@Table(name = "erp_recurring_expense", schema = "lylac_erp")
public class RecurringExpense extends BranchScopedEntity {

	@Column(name = "category_id", nullable = false)
	private Long categoryId;

	@Column(name = "payee", nullable = false, length = 120)
	private String payee;

	@Column(name = "description", length = 300)
	private String description;

	@Column(name = "supplier_gstin", length = 15)
	private String supplierGstin;

	@Column(name = "supplier_state", length = 2)
	private String supplierState;

	@Column(name = "taxable_amount", nullable = false, precision = 18, scale = 2)
	private BigDecimal taxableAmount;

	@Column(name = "gst_rate", nullable = false, precision = 5, scale = 2)
	private BigDecimal gstRate = BigDecimal.ZERO;

	@Column(name = "paid_from_account_id")
	private Long paidFromAccountId;

	@Column(name = "day_of_month", nullable = false)
	private int dayOfMonth;

	@Column(name = "next_date", nullable = false)
	private LocalDate nextDate;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	public Long getCategoryId() { return categoryId; }
	public void setCategoryId(Long v) { this.categoryId = v; }
	public String getPayee() { return payee; }
	public void setPayee(String v) { this.payee = v; }
	public String getDescription() { return description; }
	public void setDescription(String v) { this.description = v; }
	public String getSupplierGstin() { return supplierGstin; }
	public void setSupplierGstin(String v) { this.supplierGstin = v; }
	public String getSupplierState() { return supplierState; }
	public void setSupplierState(String v) { this.supplierState = v; }
	public BigDecimal getTaxableAmount() { return taxableAmount; }
	public void setTaxableAmount(BigDecimal v) { this.taxableAmount = v; }
	public BigDecimal getGstRate() { return gstRate; }
	public void setGstRate(BigDecimal v) { this.gstRate = v; }
	public Long getPaidFromAccountId() { return paidFromAccountId; }
	public void setPaidFromAccountId(Long v) { this.paidFromAccountId = v; }
	public int getDayOfMonth() { return dayOfMonth; }
	public void setDayOfMonth(int v) { this.dayOfMonth = v; }
	public LocalDate getNextDate() { return nextDate; }
	public void setNextDate(LocalDate v) { this.nextDate = v; }
	public boolean isActive() { return active; }
	public void setActive(boolean v) { this.active = v; }
}
