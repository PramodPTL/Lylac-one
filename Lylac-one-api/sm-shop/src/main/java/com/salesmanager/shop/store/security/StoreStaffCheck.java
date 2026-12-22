package com.salesmanager.shop.store.security;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.user.User;
import com.salesmanager.shop.constants.Constants;

/**
 * Whether a request on a public route comes from the staff of a store: it carries a valid admin
 * token of an active user of that store, or of a superadmin. Public product reads use it to show
 * unpublished products to the store's staff only (QA-BUG-011); the admin web edits products
 * through those reads. It never grants anything a public caller could not already do.
 */
@Component
public class StoreStaffCheck {

	private final AdminTokenUtil adminTokenUtil;
	private final UserService userService;

	public StoreStaffCheck(AdminTokenUtil adminTokenUtil, UserService userService) {
		this.adminTokenUtil = adminTokenUtil;
		this.userService = userService;
	}

	public boolean isStaffOf(HttpServletRequest request, MerchantStore store) {
		if (request == null || store == null) {
			return false;
		}
		String token = JWTTokenUtil.bearerToken(request.getHeader(HttpHeaders.AUTHORIZATION));
		if (token == null) {
			return false;
		}
		try {
			// Parsing checks the signature, the admin audience and the expiry.
			String userName = adminTokenUtil.getUsernameFromToken(token);
			User user = userService.getByUserName(userName);
			if (user == null || !user.isActive()) {
				return false;
			}
			boolean superadmin = user.getGroups() != null && user.getGroups().stream()
					.anyMatch(g -> Constants.GROUP_SUPERADMIN.equals(g.getGroupName()));
			return superadmin || (user.getMerchantStore() != null
					&& store.getCode().equals(user.getMerchantStore().getCode()));
		} catch (Exception e) {
			return false;
		}
	}
}
