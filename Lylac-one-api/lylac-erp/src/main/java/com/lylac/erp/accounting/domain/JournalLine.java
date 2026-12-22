package com.lylac.erp.accounting.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One debit or credit of a journal entry, with its branch (D24) and an optional party (supplier, customer). */
@Entity
@Table(name = "erp_journal_line", schema = "lylac_erp")
public class JournalLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "entry_id", nullable = false, updatable = false)
	private JournalEntry entry;

	@Column(name = "business_id", nullable = false, updatable = false)
	private Integer businessId;

	@Column(name = "line_no", nullable = false, updatable = false)
	private int lineNo;

	@Column(name = "account_id", nullable = false, updatable = false)
	private Long accountId;

	@Column(name = "branch_id", nullable = false, updatable = false)
	private Integer branchId;

	@Column(name = "debit", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal debit = BigDecimal.ZERO;

	@Column(name = "credit", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal credit = BigDecimal.ZERO;

	@Column(name = "party_type", length = 20, updatable = false)
	private String partyType;

	@Column(name = "party_id", updatable = false)
	private Long partyId;

	@Column(name = "description", length = 200, updatable = false)
	private String description;

	public Long getId() { return id; }
	public JournalEntry getEntry() { return entry; }
	void setEntry(JournalEntry entry) { this.entry = entry; }
	public Integer getBusinessId() { return businessId; }
	public void setBusinessId(Integer businessId) { this.businessId = businessId; }
	public int getLineNo() { return lineNo; }
	void setLineNo(int lineNo) { this.lineNo = lineNo; }
	public Long getAccountId() { return accountId; }
	public void setAccountId(Long accountId) { this.accountId = accountId; }
	public Integer getBranchId() { return branchId; }
	public void setBranchId(Integer branchId) { this.branchId = branchId; }
	public BigDecimal getDebit() { return debit; }
	public void setDebit(BigDecimal debit) { this.debit = debit; }
	public BigDecimal getCredit() { return credit; }
	public void setCredit(BigDecimal credit) { this.credit = credit; }
	public String getPartyType() { return partyType; }
	public void setPartyType(String partyType) { this.partyType = partyType; }
	public Long getPartyId() { return partyId; }
	public void setPartyId(Long partyId) { this.partyId = partyId; }
	public String getDescription() { return description; }
	public void setDescription(String description) { this.description = description; }
}
