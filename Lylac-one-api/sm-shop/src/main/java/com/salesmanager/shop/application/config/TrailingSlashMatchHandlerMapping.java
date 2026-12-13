package com.salesmanager.shop.application.config;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.server.RequestPath;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

/**
 * Keeps the Spring 5/6 trailing-slash match ({@code PathMatchConfigurer.setUseTrailingSlashMatch(true)}),
 * which Spring Framework 7 removed: a request for {@code /path/} is handled by the {@code /path} mapping
 * when no mapping matches {@code /path/} itself.
 *
 * <p>Only the handler lookup is retried without the trailing slash. The parsed request path that
 * interceptors are matched against is restored to the original path afterwards, as it was with the old
 * setting (so {@code StorefrontStoreParamInterceptor} still sees {@code /path/}; see the open
 * trailing-slash decision in PROGRESS.md). Framework 7's {@code UrlHandlerFilter} was not used because
 * it rewrites the request path for every later filter and interceptor, which would change that.</p>
 *
 * <p>Requires parsed path patterns (Boot 4's only {@code spring.mvc.pathmatch.matching-strategy}).</p>
 */
public class TrailingSlashMatchHandlerMapping extends RequestMappingHandlerMapping {

	@Override
	protected HandlerMethod lookupHandlerMethod(String lookupPath, HttpServletRequest request) throws Exception {
		HandlerMethod handlerMethod = super.lookupHandlerMethod(lookupPath, request);
		if (handlerMethod != null || lookupPath.length() < 2 || !lookupPath.endsWith("/")
				|| !ServletRequestPathUtils.hasParsedRequestPath(request)) {
			return handlerMethod;
		}
		RequestPath original = ServletRequestPathUtils.getParsedRequestPath(request);
		String fullPath = original.value();
		if (!fullPath.endsWith("/")) {
			return null;
		}
		RequestPath withoutSlash = RequestPath.parse(fullPath.substring(0, fullPath.length() - 1),
				original.contextPath().value());
		ServletRequestPathUtils.setParsedRequestPath(withoutSlash, request);
		try {
			return super.lookupHandlerMethod(lookupPath.substring(0, lookupPath.length() - 1), request);
		}
		finally {
			ServletRequestPathUtils.setParsedRequestPath(original, request);
		}
	}

}
