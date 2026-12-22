package com.lylac.erp.payments.domain;

import java.math.BigDecimal;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** A place money is kept (plan V7.3): the cash drawer, petty cash, a bank account or card and UPI receipts waiting to settle; each has its own ledger account. */
@Entity
@Table(name = "erp_cash_bank_account", schema = "lylac_erp")
public class CashBankAccount extends BusinessScopedEntity {

	public static final String CASH = "CASH";
	public static final String PETTY_CASH = "PETTY_CASH";
	public static final String BANK = "BANK";
	public static final String UPI_SETTLEMENT = "UPI_SETTLEMENT";

	@Column(name = "name", nullable = false, length = 120)
	private String name;

	@Column(name = "kind", nullable = false, length = 20, updatable = false)
	private String kind;

	@Column(name = "account_id", nullable = false, updatable = false)
	private Long accountId;

	@Column(name = "home_branch_id")
	private Integer homeBranchId;

	@Column(name = "bank_name", length = 120)
	private String bankName;

	@Column(name = "account_last4", length = 4)
	private String accountLast4;

	@Column(name = "opening_balance", nullable = false, precision = 18, scale = 2)
	private BigDecimal openingBalance = BigDecimal.ZERO;

	@Column(name = "opening_entry_id")
	private Long openingEntryId;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	public String getName() { return name; }
	public void setName(String v) { this.name = v; }
	public String getKind() { return kind; }
	public void setKind(String v) { this.kind = v; }
	public Long getAccountId() { return accountId; }
	public void setAccountId(Long v) { this.accountId = v; }
	public Integer getHomeBranchId() { return homeBranchId; }
	public void setHomeBranchId(Integer v) { this.homeBranchId = v; }
	public String getBankName() { return bankName; }
	public void setBankName(String v) { this.bankName = v; }
	public String getAccountLast4() { return accountLast4; }
	public void setAccountLast4(String v) { this.accountLast4 = v; }
	public BigDecimal getOpeningBalance() { return openingBalance; }
	public void setOpeningBalance(BigDecimal v) { this.openingBalance = v; }
	public Long getOpeningEntryId() { return openingEntryId; }
	public void setOpeningEntryId(Long v) { this.openingEntryId = v; }
	public boolean isActive() { return active; }
	public void setActive(boolean v) { this.active = v; }
}
