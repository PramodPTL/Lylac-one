package com.lylac.erp.payments.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Money received from a customer or paid to a supplier (plan V7.1); allocations say which invoices it settles, the rest is an advance. */
@Entity
@Table(name = "erp_payment", schema = "lylac_erp")
public class Payment extends BranchScopedEntity {

	public static final String IN = "IN";
	public static final String OUT = "OUT";
	public static final String POSTED = "POSTED";
	public static final String REVERSED = "REVERSED";

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "direction", nullable = false, length = 3, updatable = false)
	private String direction;

	@Column(name = "party_type", nullable = false, length = 20, updatable = false)
	private String partyType;

	@Column(name = "party_id", nullable = false, updatable = false)
	private Long partyId;

	@Column(name = "cash_bank_account_id", nullable = false, updatable = false)
	private Long cashBankAccountId;

	@Column(name = "method", nullable = false, length = 20, updatable = false)
	private String method;

	@Column(name = "amount", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal amount;

	@Column(name = "payment_date", nullable = false, updatable = false)
	private LocalDate paymentDate;

	@Column(name = "reference", length = 60, updatable = false)
	private String reference;

	@Column(name = "notes", length = 300)
	private String notes;

	@Column(name = "idempotency_key", length = 80, updatable = false)
	private String idempotencyKey;

	@Column(name = "allocated", nullable = false, precision = 18, scale = 2)
	private BigDecimal allocated = BigDecimal.ZERO;

	@Column(name = "status", nullable = false, length = 10)
	private String status = POSTED;

	@Column(name = "journal_entry_id")
	private Long journalEntryId;

	@Column(name = "reversal_entry_id")
	private Long reversalEntryId;

	@Column(name = "reversed_at")
	private Instant reversedAt;

	@Column(name = "reversal_reason", length = 200)
	private String reversalReason;

	@Column(name = "recorded_by", updatable = false)
	private Long recordedBy;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public String getNumber() { return number; }
	public void setNumber(String v) { this.number = v; }
	public String getDirection() { return direction; }
	public void setDirection(String v) { this.direction = v; }
	public String getPartyType() { return partyType; }
	public void setPartyType(String v) { this.partyType = v; }
	public Long getPartyId() { return partyId; }
	public void setPartyId(Long v) { this.partyId = v; }
	public Long getCashBankAccountId() { return cashBankAccountId; }
	public void setCashBankAccountId(Long v) { this.cashBankAccountId = v; }
	public String getMethod() { return method; }
	public void setMethod(String v) { this.method = v; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal v) { this.amount = v; }
	public LocalDate getPaymentDate() { return paymentDate; }
	public void setPaymentDate(LocalDate v) { this.paymentDate = v; }
	public String getReference() { return reference; }
	public void setReference(String v) { this.reference = v; }
	public String getNotes() { return notes; }
	public void setNotes(String v) { this.notes = v; }
	public String getIdempotencyKey() { return idempotencyKey; }
	public void setIdempotencyKey(String v) { this.idempotencyKey = v; }
	public BigDecimal getAllocated() { return allocated; }
	public void setAllocated(BigDecimal v) { this.allocated = v; }
	public String getStatus() { return status; }
	public void setStatus(String v) { this.status = v; }
	public Long getJournalEntryId() { return journalEntryId; }
	public void setJournalEntryId(Long v) { this.journalEntryId = v; }
	public Long getReversalEntryId() { return reversalEntryId; }
	public void setReversalEntryId(Long v) { this.reversalEntryId = v; }
	public Instant getReversedAt() { return reversedAt; }
	public void setReversedAt(Instant v) { this.reversedAt = v; }
	public String getReversalReason() { return reversalReason; }
	public void setReversalReason(String v) { this.reversalReason = v; }
	public Long getRecordedBy() { return recordedBy; }
	public void setRecordedBy(Long v) { this.recordedBy = v; }
	public long getVersion() { return version; }

	public java.math.BigDecimal unallocated() {
		return amount.subtract(allocated);
	}
}
