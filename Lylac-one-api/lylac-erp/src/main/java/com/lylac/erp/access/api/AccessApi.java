package com.lylac.erp.access.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.application.AccessService;
import com.lylac.erp.access.application.EmployeeAccounts;
import com.lylac.erp.access.application.EmployeeDirectory;
import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.access.domain.ErpRole;
import com.lylac.erp.access.domain.UserBranchRole;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;

/** Roles, permission catalogue and employee branch assignments (plan V1.5, V9.1). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE)
@RequiresFeature(ErpFeatures.EMPLOYEES)
public class AccessApi {

	private final AccessService access;
	private final EmployeeDirectory directory;
	private final EmployeeAccounts accounts;

	public AccessApi(AccessService access, EmployeeDirectory directory, EmployeeAccounts accounts) {
		this.access = access;
		this.directory = directory;
		this.accounts = accounts;
	}

	public record RoleView(Long id, String code, String name, boolean systemRole, Set<String> permissions) {
		static RoleView of(ErpRole r) {
			return new RoleView(r.getId(), r.getCode(), r.getName(), r.isSystemRole(), Set.copyOf(r.getPermissions()));
		}
	}

	public record RoleChange(String code, String name, Set<String> permissions) {
	}

	public record AssignmentView(Long id, Long userId, Integer branchId, Long roleId, boolean active) {
		static AssignmentView of(UserBranchRole a) {
			return new AssignmentView(a.getId(), a.getUserId(), a.getBranchId(), a.getRoleId(), a.isActive());
		}
	}

	public record AssignmentRequest(Long userId, Integer branchId, Long roleId) {
	}

	public record EmployeeView(Long userId, String userName, String name, String storeCode, boolean owner,
			boolean signInActive, List<AssignmentView> assignments) {
	}

	@GetMapping("/permissions")
	public Map<String, String> permissions() {
		return ErpPermissions.CATALOGUE;
	}

	@GetMapping("/roles")
	@RequiresErpPermission(ErpPermissions.EMPLOYEES_MANAGE)
	public List<RoleView> roles() {
		return access.roles(ErpContextHolder.current().businessId()).stream().map(RoleView::of).toList();
	}

	@PostMapping("/roles")
	@RequiresErpPermission(ErpPermissions.ROLES_MANAGE)
	public RoleView createRole(@RequestBody RoleChange change) {
		return RoleView.of(access.saveRole(ErpContextHolder.current().businessId(), null, change.code(), change.name(),
				change.permissions() == null ? Set.of() : change.permissions()));
	}

	@PutMapping("/roles/{id}")
	@RequiresErpPermission(ErpPermissions.ROLES_MANAGE)
	public RoleView updateRole(@PathVariable Long id, @RequestBody RoleChange change) {
		return RoleView.of(access.saveRole(ErpContextHolder.current().businessId(), id, null, change.name(),
				change.permissions() == null ? Set.of() : change.permissions()));
	}

	@DeleteMapping("/roles/{id}")
	@RequiresErpPermission(ErpPermissions.ROLES_MANAGE)
	public void deleteRole(@PathVariable Long id) {
		access.deleteRole(ErpContextHolder.current().businessId(), id);
	}

	@GetMapping("/employees")
	@RequiresErpPermission(ErpPermissions.EMPLOYEES_MANAGE)
	public List<EmployeeView> employees() {
		ErpContext c = ErpContextHolder.current();
		List<UserBranchRole> all = access.assignments(c.businessId());
		List<EmployeeView> result = new ArrayList<>();
		for (EmployeeDirectory.Employee e : directory.employees(c.businessId())) {
			result.add(view(e, all));
		}
		return result;
	}

	private static EmployeeView view(EmployeeDirectory.Employee e, List<UserBranchRole> all) {
		return new EmployeeView(e.userId(), e.userName(), e.name(), e.storeCode(), e.owner(), e.active(),
				all.stream().filter(a -> a.getUserId().equals(e.userId())).map(AssignmentView::of).toList());
	}

	/** Makes an employee's sign-in account in a branch, with a first password the owner passes on (V9.1). */
	@PostMapping("/employees")
	@RequiresErpPermission(ErpPermissions.EMPLOYEES_MANAGE)
	public EmployeeView createEmployee(@RequestBody EmployeeAccounts.NewEmployee in) {
		EmployeeDirectory.Employee e = accounts.create(in);
		return view(e, access.assignments(ErpContextHolder.current().businessId()));
	}

	/** Turns an employee's sign-in on or off; off also ends the sessions they have open. */
	@PutMapping("/employees/{userId}/sign-in/{active}")
	@RequiresErpPermission(ErpPermissions.EMPLOYEES_MANAGE)
	public EmployeeView setSignIn(@PathVariable Long userId, @PathVariable boolean active) {
		EmployeeDirectory.Employee e = accounts.setSignIn(userId, active);
		return view(e, access.assignments(ErpContextHolder.current().businessId()));
	}

	@PostMapping("/employees/assignments")
	@RequiresErpPermission(ErpPermissions.EMPLOYEES_MANAGE)
	public AssignmentView assign(@RequestBody AssignmentRequest request) {
		ErpContext c = ErpContextHolder.current();
		if (request.userId() == null || request.branchId() == null || request.roleId() == null) {
			throw ErpException.invalid("userId, branchId and roleId are required");
		}
		if (!c.canActIn(request.branchId())) {
			throw ErpException.notFound("Branch");
		}
		if (!directory.isEmployee(c.businessId(), request.userId())) {
			throw ErpException.notFound("Employee");
		}
		return AssignmentView.of(access.assign(c.businessId(), request.userId(), request.branchId(), request.roleId()));
	}

	@PutMapping("/employees/assignments/{id}/active/{active}")
	@RequiresErpPermission(ErpPermissions.EMPLOYEES_MANAGE)
	public void setActive(@PathVariable Long id, @PathVariable boolean active) {
		access.setActive(ErpContextHolder.current().businessId(), id, active);
	}
}
