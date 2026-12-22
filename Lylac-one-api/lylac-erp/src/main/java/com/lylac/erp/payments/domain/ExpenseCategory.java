package com.lylac.erp.payments.domain;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** A kind of expense and the ledger account it posts to (plan V7.5). */
@Entity
@Table(name = "erp_expense_category", schema = "lylac_erp")
public class ExpenseCategory extends BusinessScopedEntity {

	@Column(name = "name", nullable = false, length = 80)
	private String name;

	@Column(name = "account_id", nullable = false)
	private Long accountId;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	public String getName() { return name; }
	public void setName(String v) { this.name = v; }
	public Long getAccountId() { return accountId; }
	public void setAccountId(Long v) { this.accountId = v; }
	public boolean isActive() { return active; }
	public void setActive(boolean v) { this.active = v; }
}
