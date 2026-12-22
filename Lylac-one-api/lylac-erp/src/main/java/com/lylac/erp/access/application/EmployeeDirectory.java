package com.lylac.erp.access.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.user.User;

/**
 * Employees of a business: the admin users of its stores (business store and branch stores).
 * User accounts themselves are still created in user management (v1 screens).
 */
@Service
public class EmployeeDirectory {

	public record Employee(Long userId, String userName, String name, String storeCode, boolean owner) {
	}

	private final UserService users;
	private final MerchantStoreService stores;
	private final OrganisationService organisation;

	public EmployeeDirectory(UserService users, MerchantStoreService stores, OrganisationService organisation) {
		this.users = users;
		this.stores = stores;
		this.organisation = organisation;
	}

	@Transactional(readOnly = true)
	public List<Employee> employees(Integer businessId) {
		List<Employee> result = new ArrayList<>();
		for (Branch b : organisation.branches(businessId)) {
			try {
				MerchantStore store = stores.getById(b.getStoreId());
				for (User u : users.listByStore(store)) {
					boolean owner = b.isHead() && u.getGroups().stream()
							.anyMatch(g -> Set.of("ADMIN", "ADMIN_RETAILER").contains(g.getGroupName()));
					String name = ((u.getFirstName() == null ? "" : u.getFirstName()) + " "
							+ (u.getLastName() == null ? "" : u.getLastName())).trim();
					result.add(new Employee(u.getId(), u.getAdminName(), name, store.getCode(), owner));
				}
			} catch (Exception e) {
				throw new IllegalStateException("Cannot list users of branch " + b.getCode(), e);
			}
		}
		return result;
	}

	@Transactional(readOnly = true)
	public boolean isEmployee(Integer businessId, Long userId) {
		return employees(businessId).stream().anyMatch(e -> e.userId().equals(userId));
	}
}
