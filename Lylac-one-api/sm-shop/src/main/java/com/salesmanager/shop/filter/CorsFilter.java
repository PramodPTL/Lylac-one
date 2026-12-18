package com.salesmanager.shop.filter;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Adds CORS headers to {@code /api/**} and {@code /services/**} responses for allowed origins only.
 * Lylac-One: the allow-list lives in {@link CorsOriginPolicy}; Shopizer echoed any origin.
 */
public class CorsFilter implements HandlerInterceptor {

	@Inject
	private CorsOriginPolicy corsOriginPolicy;

	public CorsFilter() {

	}

	@Override
	public boolean preHandle(
			HttpServletRequest request,
			HttpServletResponse response,
			Object handler) throws Exception {

		corsOriginPolicy.apply(request, response);
		return true;
	}
}
