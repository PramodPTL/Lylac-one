package com.lylac.erp.payments.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Money moved between two cash or bank accounts, or card and UPI receipts settled into the bank less charges (plan V7.3). */
@Entity
@Table(name = "erp_cash_transfer", schema = "lylac_erp")
public class CashTransfer extends BranchScopedEntity {

	public static final String TRANSFER = "TRANSFER";
	public static final String SETTLEMENT = "SETTLEMENT";

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "kind", nullable = false, length = 12, updatable = false)
	private String kind;

	@Column(name = "from_account_id", nullable = false, updatable = false)
	private Long fromAccountId;

	@Column(name = "to_account_id", nullable = false, updatable = false)
	private Long toAccountId;

	@Column(name = "amount", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal amount;

	@Column(name = "charges", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal charges = BigDecimal.ZERO;

	@Column(name = "transfer_date", nullable = false, updatable = false)
	private LocalDate transferDate;

	@Column(name = "reference", length = 60, updatable = false)
	private String reference;

	@Column(name = "journal_entry_id")
	private Long journalEntryId;

	public String getNumber() { return number; }
	public void setNumber(String v) { this.number = v; }
	public String getKind() { return kind; }
	public void setKind(String v) { this.kind = v; }
	public Long getFromAccountId() { return fromAccountId; }
	public void setFromAccountId(Long v) { this.fromAccountId = v; }
	public Long getToAccountId() { return toAccountId; }
	public void setToAccountId(Long v) { this.toAccountId = v; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal v) { this.amount = v; }
	public BigDecimal getCharges() { return charges; }
	public void setCharges(BigDecimal v) { this.charges = v; }
	public LocalDate getTransferDate() { return transferDate; }
	public void setTransferDate(LocalDate v) { this.transferDate = v; }
	public String getReference() { return reference; }
	public void setReference(String v) { this.reference = v; }
	public Long getJournalEntryId() { return journalEntryId; }
	public void setJournalEntryId(Long v) { this.journalEntryId = v; }
}
