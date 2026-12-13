package com.salesmanager.shop.store.api.filter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Lylac One storefront interceptor that requires explicit store selection for
 * public storefront endpoints.
 */
public class StorefrontStoreParamInterceptor implements HandlerInterceptor {

	private static final Logger LOGGER = LoggerFactory.getLogger(StorefrontStoreParamInterceptor.class);

	private static final String[] STOREFRONT_PREFIXES = {
			"/api/v1/products",
			"/api/v1/product/",
			"/api/v1/category",
			"/api/v1/search",
			"/api/v1/store"
	};

	private static final String[] ADMIN_PREFIXES = {
			"/api/v1/private/"
	};

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
			throws Exception {

		String uri = request.getRequestURI();

		for (String adminPrefix : ADMIN_PREFIXES) {
			if (uri.contains(adminPrefix)) {
				return true;
			}
		}

		boolean isStorefrontEndpoint = false;
		for (String prefix : STOREFRONT_PREFIXES) {
			if (uri.contains(prefix)) {
				isStorefrontEndpoint = true;
				break;
			}
		}

		if (!isStorefrontEndpoint) {
			return true;
		}

		String storeParam = request.getParameter("store");
		if (storeParam == null || storeParam.trim().isEmpty()) {
			LOGGER.warn("[Lylac One] Storefront request to [{}] missing required ?store= parameter", uri);
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			response.setContentType("application/json");
			response.getWriter().write(
					"{\"error\":\"Missing required parameter\","
						+ "\"message\":\"A ?store=STORE_CODE parameter is required for storefront requests.\","
						+ "\"status\":400}"
			);
			return false;
		}

		return true;
	}
}
