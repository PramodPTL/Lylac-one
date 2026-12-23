package com.salesmanager.shop.store.security;

import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import com.salesmanager.shop.store.api.exception.ForbiddenException;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.controller.user.facade.UserFacade;

/**
 * Enforces {@link PrivateWriteRoles} before an admin write, or a read of payment or shipping settings, runs.
 * Store ownership stays with the handlers.
 */
public class PrivateWriteRoleInterceptor implements HandlerInterceptor {

	private static final Set<String> READS = Set.of("GET", "HEAD");

	private final UserFacade userFacade;

	public PrivateWriteRoleInterceptor(UserFacade userFacade) {
		this.userFacade = userFacade;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if ("OPTIONS".equals(request.getMethod())) {
			return true;
		}
		Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
		String route = pattern != null ? pattern.toString() : request.getRequestURI();
		if (READS.contains(request.getMethod()) && !PrivateWriteRoles.guardsRead(route)) {
			return true;
		}
		String user = userFacade.authenticatedUser();
		if (user == null) {
			throw new UnauthorizedException();
		}
		try {
			userFacade.authorizedGroup(user, PrivateWriteRoles.rolesFor(route));
		} catch (UnauthorizedException e) {
			// 403, not 401: the caller is signed in, and the admin app signs out on a 401
			throw new ForbiddenException("Your role does not allow this");
		}
		return true;
	}
}
