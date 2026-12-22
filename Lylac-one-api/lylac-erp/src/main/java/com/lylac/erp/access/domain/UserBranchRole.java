package com.lylac.erp.access.domain;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Gives an admin user a role in one branch (plan V1.5). A user may hold roles in several branches. */
@Entity
@Table(name = "erp_user_branch_role", schema = "lylac_erp")
public class UserBranchRole extends BusinessScopedEntity {

	/** Shopizer admin user id (salesmanager.user). */
	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(name = "branch_id", nullable = false)
	private Integer branchId;

	@Column(name = "role_id", nullable = false)
	private Long roleId;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	public Long getUserId() { return userId; }
	public void setUserId(Long userId) { this.userId = userId; }
	public Integer getBranchId() { return branchId; }
	public void setBranchId(Integer branchId) { this.branchId = branchId; }
	public Long getRoleId() { return roleId; }
	public void setRoleId(Long roleId) { this.roleId = roleId; }
	public boolean isActive() { return active; }
	public void setActive(boolean active) { this.active = active; }
}
