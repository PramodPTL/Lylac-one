package com.lylac.erp.access.application;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.access.domain.ErpRole;
import com.lylac.erp.access.domain.UserBranchRole;
import com.lylac.erp.access.infrastructure.ErpRoleRepository;
import com.lylac.erp.access.infrastructure.UserBranchRoleRepository;
import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.error.ErpException;

/** Store-scoped ERP roles and branch assignments (plan V1.5, V9.1, decision D9). */
@Service
public class AccessService {

	private final ErpRoleRepository roles;
	private final UserBranchRoleRepository assignments;
	private final AuditService audit;

	public AccessService(ErpRoleRepository roles, UserBranchRoleRepository assignments, AuditService audit) {
		this.roles = roles;
		this.assignments = assignments;
		this.audit = audit;
	}

	@Transactional
	public void seedRoles(Integer businessId) {
		Map<String, String> names = Map.of("MANAGER", "Manager", "PHARMACIST", "Pharmacist", "CASHIER", "Cashier");
		for (Map.Entry<String, Set<String>> e : ErpPermissions.SYSTEM_ROLES.entrySet()) {
			if (roles.findByBusinessIdAndCode(businessId, e.getKey()).isPresent()) {
				continue;
			}
			ErpRole role = new ErpRole();
			role.setBusinessId(businessId);
			role.setCode(e.getKey());
			role.setName(names.get(e.getKey()));
			role.setSystemRole(true);
			role.getPermissions().addAll(e.getValue());
			roles.save(role);
		}
	}

	@Transactional(readOnly = true)
	public List<ErpRole> roles(Integer businessId) {
		return roles.findByBusinessIdOrderByIdAsc(businessId);
	}

	@Transactional
	public ErpRole saveRole(Integer businessId, Long id, String code, String name, Set<String> permissions) {
		Set<String> unknown = new HashSet<>(permissions);
		unknown.removeAll(ErpPermissions.CATALOGUE.keySet());
		if (!unknown.isEmpty()) {
			throw ErpException.invalid("Unknown permissions: " + unknown);
		}
		ErpRole role;
		if (id == null) {
			if (code == null || !code.matches("[A-Z][A-Z0-9_]{1,39}")) {
				throw ErpException.invalid("Role code must be 2 to 40 capital letters, digits or _");
			}
			if (roles.findByBusinessIdAndCode(businessId, code).isPresent()) {
				throw ErpException.conflict("DUPLICATE", "A role with this code exists");
			}
			role = new ErpRole();
			role.setBusinessId(businessId);
			role.setCode(code);
		} else {
			role = roles.findByBusinessIdAndId(businessId, id).orElseThrow(() -> ErpException.notFound("Role"));
		}
		if (name == null || name.isBlank()) {
			throw ErpException.invalid("Role name is required");
		}
		Set<String> before = new LinkedHashSet<>(role.getPermissions());
		role.setName(name.trim());
		role.getPermissions().clear();
		role.getPermissions().addAll(permissions);
		role = roles.save(role);
		audit.record("ErpRole", role.getId(), id == null ? "CREATE" : "UPDATE", before, permissions);
		return role;
	}

	@Transactional
	public void deleteRole(Integer businessId, Long id) {
		ErpRole role = roles.findByBusinessIdAndId(businessId, id).orElseThrow(() -> ErpException.notFound("Role"));
		if (role.isSystemRole()) {
			throw ErpException.invalid("Seeded roles cannot be deleted");
		}
		if (assignments.countByBusinessIdAndRoleIdAndActiveTrue(businessId, id) > 0) {
			throw ErpException.conflict("IN_USE", "The role is assigned to employees");
		}
		roles.delete(role);
		audit.record("ErpRole", id, "DELETE", role.getCode(), null);
	}

	@Transactional(readOnly = true)
	public List<UserBranchRole> assignments(Integer businessId) {
		return assignments.findByBusinessIdOrderByUserIdAscBranchIdAsc(businessId);
	}

	@Transactional(readOnly = true)
	public List<UserBranchRole> activeAssignments(Integer businessId, Long userId) {
		return assignments.findByBusinessIdAndUserIdAndActiveTrue(businessId, userId);
	}

	/** Permissions a user holds in one branch: the union of their active roles there. */
	@Transactional(readOnly = true)
	public Set<String> permissions(Integer businessId, Long userId, Integer branchId) {
		List<Long> roleIds = assignments.findByBusinessIdAndUserIdAndActiveTrue(businessId, userId).stream()
				.filter(a -> a.getBranchId().equals(branchId)).map(UserBranchRole::getRoleId).toList();
		Set<String> permissions = new HashSet<>();
		if (!roleIds.isEmpty()) {
			roles.findByBusinessIdAndIdIn(businessId, roleIds).forEach(r -> permissions.addAll(r.getPermissions()));
		}
		return permissions;
	}

	@Transactional
	public UserBranchRole assign(Integer businessId, Long userId, Integer branchId, Long roleId) {
		roles.findByBusinessIdAndId(businessId, roleId).orElseThrow(() -> ErpException.notFound("Role"));
		UserBranchRole a = assignments.findByBusinessIdAndUserIdAndBranchIdAndRoleId(businessId, userId, branchId, roleId)
				.orElseGet(UserBranchRole::new);
		if (a.getId() == null) {
			a.setBusinessId(businessId);
			a.setUserId(userId);
			a.setBranchId(branchId);
			a.setRoleId(roleId);
		}
		a.setActive(true);
		a = assignments.save(a);
		audit.record("UserBranchRole", a.getId(), "ASSIGN", null,
				Map.of("userId", userId, "branchId", branchId, "roleId", roleId));
		return a;
	}

	@Transactional
	public void setActive(Integer businessId, Long assignmentId, boolean active) {
		UserBranchRole a = assignments.findByBusinessIdAndId(businessId, assignmentId)
				.orElseThrow(() -> ErpException.notFound("Assignment"));
		a.setActive(active);
		audit.record("UserBranchRole", assignmentId, active ? "ACTIVATE" : "DEACTIVATE", null, null);
	}
}
