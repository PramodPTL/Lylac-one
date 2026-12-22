package com.lylac.erp.access.domain;

import java.util.HashSet;
import java.util.Set;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

/** A role of one business: the seeded Manager, Pharmacist and Cashier, or a custom role (plan V1.5, V9.1). */
@Entity
@Table(name = "erp_role", schema = "lylac_erp")
public class ErpRole extends BusinessScopedEntity {

	@Column(name = "code", nullable = false, length = 40)
	private String code;

	@Column(name = "name", nullable = false, length = 100)
	private String name;

	/** Seeded roles can be edited but not deleted. */
	@Column(name = "system_role", nullable = false)
	private boolean systemRole;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "erp_role_permission", schema = "lylac_erp", joinColumns = @JoinColumn(name = "role_id"))
	@Column(name = "permission_code", nullable = false, length = 60)
	private Set<String> permissions = new HashSet<>();

	public String getCode() { return code; }
	public void setCode(String code) { this.code = code; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public boolean isSystemRole() { return systemRole; }
	public void setSystemRole(boolean systemRole) { this.systemRole = systemRole; }
	public Set<String> getPermissions() { return permissions; }
}
