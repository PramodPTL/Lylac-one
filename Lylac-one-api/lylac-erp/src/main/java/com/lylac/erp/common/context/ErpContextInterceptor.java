package com.lylac.erp.common.context;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.common.security.AllowBeforeActivation;
import com.lylac.erp.common.security.PlatformEndpoint;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.entitlement.application.EntitlementService;
import com.lylac.erp.organisation.application.OrganisationService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Runs before every ERP endpoint (/api/v1/private/erp/**): resolves the ERP context from the token,
 * then checks, in order, platform versus pharmacy endpoint, activation, plan feature and permission.
 * The admin security chain has already required a valid admin token for the path.
 */
@Component
public class ErpContextInterceptor implements HandlerInterceptor {

	private final ErpContextResolver resolver;
	private final OrganisationService organisation;
	private final EntitlementService entitlements;

	public ErpContextInterceptor(ErpContextResolver resolver, OrganisationService organisation,
			EntitlementService entitlements) {
		this.resolver = resolver;
		this.organisation = organisation;
		this.entitlements = entitlements;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if (!(handler instanceof HandlerMethod method)) {
			return true;
		}
		ErpContext context = resolver.resolve(request.getHeader(ErpContextResolver.BRANCH_HEADER));
		boolean platformEndpoint = find(method, PlatformEndpoint.class) != null;
		if (platformEndpoint != context.platform()) {
			throw ErpException.notFound("Endpoint");
		}
		if (!context.platform()) {
			if (find(method, AllowBeforeActivation.class) == null) {
				organisation.requireSettings(context.businessId());
			}
			RequiresFeature feature = find(method, RequiresFeature.class);
			if (feature != null && !entitlements.features(context.businessId()).contains(feature.value())) {
				throw ErpException.featureDisabled(feature.value());
			}
			RequiresErpPermission permission = find(method, RequiresErpPermission.class);
			if (permission != null && !context.has(permission.value())) {
				throw ErpException.forbidden("Missing permission " + permission.value());
			}
		}
		ErpContextHolder.set(context);
		return true;
	}

	@Override
	public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
			Exception ex) {
		ErpContextHolder.clear();
	}

	private static <A extends java.lang.annotation.Annotation> A find(HandlerMethod method, Class<A> type) {
		A onMethod = AnnotatedElementUtils.findMergedAnnotation(method.getMethod(), type);
		return onMethod != null ? onMethod : AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), type);
	}
}
