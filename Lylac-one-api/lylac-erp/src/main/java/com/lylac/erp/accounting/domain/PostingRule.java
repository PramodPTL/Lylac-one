package com.lylac.erp.accounting.domain;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Which account a posting role uses in a book (plan V3.5): documents post by role (STOCK, PAYABLE,
 * SALES, COGS, ...), so a business can point a role at another account without code changes.
 */
@Entity
@Table(name = "erp_posting_rule", schema = "lylac_erp")
public class PostingRule extends BusinessScopedEntity {

	@Column(name = "book_id", nullable = false, updatable = false)
	private Long bookId;

	@Column(name = "role", nullable = false, length = 30, updatable = false)
	private String role;

	@Column(name = "account_id", nullable = false)
	private Long accountId;

	public Long getBookId() { return bookId; }
	public void setBookId(Long bookId) { this.bookId = bookId; }
	public String getRole() { return role; }
	public void setRole(String role) { this.role = role; }
	public Long getAccountId() { return accountId; }
	public void setAccountId(Long accountId) { this.accountId = accountId; }
}
