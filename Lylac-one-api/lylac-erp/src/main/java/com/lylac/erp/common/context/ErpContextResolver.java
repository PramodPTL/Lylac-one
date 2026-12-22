package com.lylac.erp.common.context;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.lylac.erp.access.application.AccessService;
import com.lylac.erp.access.domain.UserBranchRole;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.user.Group;
import com.salesmanager.core.model.user.User;

/**
 * Builds the ERP context from the authenticated admin user (plan V1.3, baseline 4.4):
 * <ul>
 * <li>SUPERADMIN users act for the platform and never inside a pharmacy business (baseline 13.9).</li>
 * <li>The business is the top-most store above the user's store (decision D2).</li>
 * <li>The owner is a user of the business store itself in an owner group; they may act in every branch.</li>
 * <li>Any other user acts only in branches where they hold an active role.</li>
 * <li>A requested branch the user may not act in is answered as not found.</li>
 * </ul>
 * This replaces, for the ERP, the parent-store access rule of UserFacadeImpl.authorizedStore.
 */
@Component
public class ErpContextResolver {

	public static final String BRANCH_HEADER = "X-Lylac-Branch";
	static final Set<String> OWNER_GROUPS = Set.of("ADMIN", "ADMIN_RETAILER");
	static final String SUPERADMIN = "SUPERADMIN";

	private final UserService users;
	private final OrganisationService organisation;
	private final AccessService access;
	private final TransactionTemplate tx;

	public ErpContextResolver(UserService users, OrganisationService organisation, AccessService access,
			PlatformTransactionManager transactionManager) {
		this.users = users;
		this.organisation = organisation;
		this.access = access;
		this.tx = new TransactionTemplate(transactionManager);
		this.tx.setReadOnly(true);
	}

	public ErpContext resolve(String requestedBranch) {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth == null || auth instanceof AnonymousAuthenticationToken || !auth.isAuthenticated()) {
			throw ErpException.forbidden("Sign in as a store user");
		}
		String userName = auth.getName();
		return tx.execute(status -> build(userName, requestedBranch));
	}

	private ErpContext build(String userName, String requestedBranch) {
		User user;
		try {
			user = users.getByUserName(userName);
		} catch (Exception e) {
			user = null;
		}
		if (user == null || !user.isActive()) {
			throw ErpException.forbidden("Unknown or inactive user");
		}
		Set<String> groups = user.getGroups() == null ? Set.of()
				: user.getGroups().stream().map(Group::getGroupName).collect(Collectors.toSet());
		if (groups.contains(SUPERADMIN)) {
			return new ErpContext(user.getId(), userName, ErpContext.PLATFORM_BUSINESS, null, null, false, true, false,
					Set.of(), Set.of());
		}
		MerchantStore own = user.getMerchantStore();
		MerchantStore business = OrganisationService.businessOf(own);
		Integer businessId = business.getId();
		boolean owner = own.getId().equals(businessId) && groups.stream().anyMatch(OWNER_GROUPS::contains);

		boolean active = organisation.settings(businessId).isPresent();
		Set<Integer> allowed = new LinkedHashSet<>();
		if (!active) {
			// before activation only the owner reaches the ERP, in the business store
			if (!owner) {
				throw ErpException.notFound("ERP");
			}
			allowed.add(businessId);
		} else if (owner) {
			organisation.branches(businessId).stream().filter(Branch::isActive).map(Branch::getStoreId)
					.forEach(allowed::add);
		} else {
			List<UserBranchRole> roles = access.activeAssignments(businessId, user.getId());
			Set<Integer> activeBranches = organisation.branches(businessId).stream().filter(Branch::isActive)
					.map(Branch::getStoreId).collect(Collectors.toSet());
			roles.stream().map(UserBranchRole::getBranchId).filter(activeBranches::contains).forEach(allowed::add);
		}
		if (allowed.isEmpty()) {
			throw ErpException.notFound("ERP");
		}
		Integer branchId;
		if (requestedBranch == null || requestedBranch.isBlank()) {
			branchId = allowed.contains(businessId) ? businessId : allowed.iterator().next();
		} else {
			try {
				branchId = Integer.valueOf(requestedBranch.trim());
			} catch (NumberFormatException e) {
				throw ErpException.notFound("Branch");
			}
			if (!allowed.contains(branchId)) {
				throw ErpException.notFound("Branch");
			}
		}
		String branchCode = active ? organisation.branchCode(businessId, branchId) : "MAIN";
		Set<String> permissions = owner ? Set.of() : access.permissions(businessId, user.getId(), branchId);
		return new ErpContext(user.getId(), userName, businessId, branchId, branchCode, owner, false, false,
				permissions, Set.copyOf(allowed));
	}
}
