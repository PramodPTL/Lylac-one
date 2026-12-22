package com.lylac.erp.access.application;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.business.services.user.GroupService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.user.Group;
import com.salesmanager.core.model.user.User;

/**
 * Employee sign-in accounts made from the ERP (plan V9.1). An employee is an admin user of the
 * branch store they work in, in the v1 group {@value #GROUP}, which lets them sign in to the admin
 * app; what they can do in the ERP comes only from their branch role. Turning sign-in off stops new
 * sign-ins and every token the employee already holds (the admin token check reads the flag).
 */
@Service
public class EmployeeAccounts {

	public static final String GROUP = "ADMIN_ORDER";
	/** The same rule as v1 user management: 6 to 12 characters with a lower-case letter, a capital and a digit. */
	private static final Pattern PASSWORD = Pattern.compile("((?=.*[a-z])(?=.*\\d)(?=.*[A-Z]).{6,12})");
	private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

	public record NewEmployee(String email, String firstName, String lastName, String password, Integer branchId,
			Long roleId) {
	}

	private final UserService users;
	private final GroupService groups;
	private final LanguageService languages;
	private final MerchantStoreService stores;
	private final PasswordEncoder passwords;
	private final OrganisationService organisation;
	private final EmployeeDirectory directory;
	private final AccessService access;
	private final AuditService audit;

	public EmployeeAccounts(UserService users, GroupService groups, LanguageService languages,
			MerchantStoreService stores, PasswordEncoder passwords, OrganisationService organisation,
			EmployeeDirectory directory, AccessService access, AuditService audit) {
		this.users = users;
		this.groups = groups;
		this.languages = languages;
		this.stores = stores;
		this.passwords = passwords;
		this.organisation = organisation;
		this.directory = directory;
		this.access = access;
		this.audit = audit;
	}

	/** Makes the account in the branch's store and, when a role is given, assigns it there. */
	@Transactional
	public EmployeeDirectory.Employee create(NewEmployee in) {
		ErpContext c = ErpContextHolder.current();
		if (in.branchId() == null || !c.canActIn(in.branchId())) {
			throw ErpException.notFound("Branch");
		}
		Branch branch = organisation.branch(c.businessId(), in.branchId());
		String email = in.email() == null ? "" : in.email().trim().toLowerCase(Locale.ROOT);
		if (!EMAIL.matcher(email).matches() || email.length() > 100) {
			throw ErpException.invalid("A valid e-mail address is needed; the employee signs in with it");
		}
		if (in.firstName() == null || in.firstName().isBlank()) {
			throw ErpException.invalid("A first name is needed");
		}
		if (in.password() == null || !PASSWORD.matcher(in.password()).matches()) {
			throw ErpException.invalid(
					"The first password needs 6 to 12 characters with a lower-case letter, a capital and a digit");
		}
		if (users.existByUserNameIgnoreCase(email)) {
			throw ErpException.conflict("USER_EXISTS", "Someone already signs in with " + email);
		}
		try {
			MerchantStore store = stores.getById(branch.getStoreId());
			Group group = groups.findByName(GROUP);
			if (group == null) {
				throw new IllegalStateException("Group " + GROUP + " is missing");
			}
			User u = new User();
			u.setAdminName(email);
			u.setAdminEmail(email);
			u.setFirstName(in.firstName().trim());
			u.setLastName(in.lastName() == null ? "" : in.lastName().trim());
			u.setAdminPassword(passwords.encode(in.password()));
			u.setMerchantStore(store);
			u.setDefaultLanguage(languages.defaultLanguage());
			u.setGroups(new java.util.ArrayList<>(List.of(group)));
			u.setActive(true);
			users.saveOrUpdate(u);
			audit.record("Employee", u.getId(), "CREATE", null, Map.of("userName", email, "branch", branch.getCode()));
			if (in.roleId() != null) {
				access.assign(c.businessId(), u.getId(), in.branchId(), in.roleId());
			}
			return directory.employees(c.businessId()).stream().filter(e -> e.userId().equals(u.getId())).findFirst()
					.orElseThrow();
		} catch (ServiceException e) {
			throw new IllegalStateException("Cannot create the employee account", e);
		}
	}

	/** Turns an employee's sign-in on or off. The owner's and one's own sign-in cannot be turned off here. */
	@Transactional
	public EmployeeDirectory.Employee setSignIn(Long userId, boolean active) {
		ErpContext c = ErpContextHolder.current();
		EmployeeDirectory.Employee e = directory.employees(c.businessId()).stream()
				.filter(x -> x.userId().equals(userId)).findFirst().orElseThrow(() -> ErpException.notFound("Employee"));
		if (!c.canActIn(e.storeId())) {
			throw ErpException.notFound("Employee");
		}
		if (!active && e.owner()) {
			throw ErpException.conflict("OWNER", "The owner's sign-in cannot be turned off");
		}
		if (!active && userId.equals(c.userId())) {
			throw ErpException.conflict("SELF", "You cannot turn off your own sign-in");
		}
		try {
			User u = users.getById(userId);
			if (u.isActive() != active) {
				u.setActive(active);
				users.saveOrUpdate(u);
				audit.record("Employee", userId, active ? "SIGN_IN_ON" : "SIGN_IN_OFF", null,
						Map.of("userName", u.getAdminName()));
			}
		} catch (ServiceException ex) {
			throw new IllegalStateException("Cannot change the employee's sign-in", ex);
		}
		return directory.employees(c.businessId()).stream().filter(x -> x.userId().equals(userId)).findFirst()
				.orElseThrow();
	}
}
