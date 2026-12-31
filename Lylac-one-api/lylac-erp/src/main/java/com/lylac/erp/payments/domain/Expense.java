package com.lylac.erp.payments.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** A business expense (plan V7.5): its category, payee, GST when the bill carries the supplier’s GSTIN, and how it was paid. */
@Entity
@Table(name = "erp_expense", schema = "lylac_erp")
public class Expense extends BranchScopedEntity {

	/** The GST registration it was issued under (ADR 0054); null for an unregistered business. */
	@Column(name = "registration_id")
	private Long registrationId;

	/** The business's GSTIN printed on it when issued (the seller GSTIN on a sale). */
	@Column(name = "own_gstin", length = 15)
	private String ownGstin;

	public static final String POSTED = "POSTED";
	public static final String PENDING_APPROVAL = "PENDING_APPROVAL";
	public static final String REVERSED = "REVERSED";

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "expense_date", nullable = false)
	private LocalDate expenseDate;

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

	@Column(name = "cgst", nullable = false, precision = 18, scale = 2)
	private BigDecimal cgst = BigDecimal.ZERO;

	@Column(name = "sgst", nullable = false, precision = 18, scale = 2)
	private BigDecimal sgst = BigDecimal.ZERO;

	@Column(name = "igst", nullable = false, precision = 18, scale = 2)
	private BigDecimal igst = BigDecimal.ZERO;

	@Column(name = "gst_claimed", nullable = false)
	private boolean gstClaimed;

	@Column(name = "total", nullable = false, precision = 18, scale = 2)
	private BigDecimal total = BigDecimal.ZERO;

	@Column(name = "paid_date")
	private LocalDate paidDate;

	@Column(name = "payment_reference", length = 60)
	private String paymentReference;

	@Column(name = "status", nullable = false, length = 20)
	private String status = POSTED;

	@Column(name = "journal_entry_id")
	private Long journalEntryId;

	@Column(name = "payment_entry_id")
	private Long paymentEntryId;

	@Column(name = "recurring_id")
	private Long recurringId;

	@Column(name = "idempotency_key", length = 120, updatable = false)
	private String idempotencyKey;

	@Column(name = "has_receipt", nullable = false)
	private boolean hasReceipt;

	@Column(name = "recorded_by", updatable = false)
	private Long recordedBy;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public String getNumber() { return number; }
	public void setNumber(String v) { this.number = v; }
	public LocalDate getExpenseDate() { return expenseDate; }
	public void setExpenseDate(LocalDate v) { this.expenseDate = v; }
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
	public BigDecimal getCgst() { return cgst; }
	public void setCgst(BigDecimal v) { this.cgst = v; }
	public BigDecimal getSgst() { return sgst; }
	public void setSgst(BigDecimal v) { this.sgst = v; }
	public BigDecimal getIgst() { return igst; }
	public void setIgst(BigDecimal v) { this.igst = v; }
	public boolean isGstClaimed() { return gstClaimed; }
	public void setGstClaimed(boolean v) { this.gstClaimed = v; }
	public BigDecimal getTotal() { return total; }
	public void setTotal(BigDecimal v) { this.total = v; }
	public LocalDate getPaidDate() { return paidDate; }
	public void setPaidDate(LocalDate v) { this.paidDate = v; }
	public String getPaymentReference() { return paymentReference; }
	public void setPaymentReference(String v) { this.paymentReference = v; }
	public String getStatus() { return status; }
	public void setStatus(String v) { this.status = v; }
	public Long getJournalEntryId() { return journalEntryId; }
	public void setJournalEntryId(Long v) { this.journalEntryId = v; }
	public Long getPaymentEntryId() { return paymentEntryId; }
	public void setPaymentEntryId(Long v) { this.paymentEntryId = v; }
	public Long getRecurringId() { return recurringId; }
	public void setRecurringId(Long v) { this.recurringId = v; }
	public String getIdempotencyKey() { return idempotencyKey; }
	public void setIdempotencyKey(String v) { this.idempotencyKey = v; }
	public boolean isHasReceipt() { return hasReceipt; }
	public void setHasReceipt(boolean v) { this.hasReceipt = v; }
	public Long getRecordedBy() { return recordedBy; }
	public void setRecordedBy(Long v) { this.recordedBy = v; }
	public long getVersion() { return version; }

	public Long getRegistrationId() { return registrationId; }
	public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
	public String getOwnGstin() { return ownGstin; }
	public void setOwnGstin(String ownGstin) { this.ownGstin = ownGstin; }
}
