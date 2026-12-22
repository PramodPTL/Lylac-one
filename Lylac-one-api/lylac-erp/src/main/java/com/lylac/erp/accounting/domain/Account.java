package com.lylac.erp.accounting.domain;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/** An account in a book's chart (plan V3.2). Group accounts only total their children; lines post to the others. */
@Entity
@Table(name = "erp_account", schema = "lylac_erp")
public class Account extends BusinessScopedEntity {

	@Column(name = "book_id", nullable = false, updatable = false)
	private Long bookId;

	@Column(name = "code", nullable = false, length = 20)
	private String code;

	@Column(name = "name", nullable = false, length = 120)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(name = "account_type", nullable = false, length = 20, updatable = false)
	private AccountType type;

	@Column(name = "parent_id")
	private Long parentId;

	@Column(name = "group_account", nullable = false)
	private boolean group;

	/**
	 * Role of a control account that documents post to by role, never chosen by hand (for example
	 * RECEIVABLE, PAYABLE, STOCK, OUTPUT_CGST); null for ordinary accounts.
	 */
	@Column(name = "control_role", length = 30)
	private String controlRole;

	/** Created from the template; can be renamed but not deleted. */
	@Column(name = "system_account", nullable = false)
	private boolean system;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	public Long getBookId() { return bookId; }
	public void setBookId(Long bookId) { this.bookId = bookId; }
	public String getCode() { return code; }
	public void setCode(String code) { this.code = code; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public AccountType getType() { return type; }
	public void setType(AccountType type) { this.type = type; }
	public Long getParentId() { return parentId; }
	public void setParentId(Long parentId) { this.parentId = parentId; }
	public boolean isGroup() { return group; }
	public void setGroup(boolean group) { this.group = group; }
	public String getControlRole() { return controlRole; }
	public void setControlRole(String controlRole) { this.controlRole = controlRole; }
	public boolean isSystem() { return system; }
	public void setSystem(boolean system) { this.system = system; }
	public boolean isActive() { return active; }
	public void setActive(boolean active) { this.active = active; }
}
