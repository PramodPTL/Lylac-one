package com.salesmanager.shop.store.api.filter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.salesmanager.shop.application.config.MerchantStoreArgumentResolver;
import com.salesmanager.shop.store.api.exception.RestApiException;

/**
 * Lylac One: rejects public storefront API calls that do not name a store.
 *
 * <p>Shopizer's {@link MerchantStoreArgumentResolver} silently falls back to the
 * {@code DEFAULT} store when {@code ?store=} is missing, which would serve the
 * DEFAULT catalog to a pharmacy's customers. This interceptor rejects such calls
 * with a {@link RestApiException}, which {@code RestErrorHandler} maps to
 * {@code 400 Bad Request}. It is registered for the catalog and search paths in
 * {@code WebConfig} and controlled by {@code lylac.storefront.enforce-store-param}.
 *
 * <p>This is a guard against the silent fallback only. It does not authorize
 * anything and does not check that the store exists; the argument resolver and
 * the store facade still do that.
 */
public class StorefrontStoreParamInterceptor implements HandlerInterceptor {

	public static final String ERROR_CODE = "400";
	public static final String ERROR_MESSAGE = "Missing required request parameter 'store'";

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {

		// CORS preflight requests do not carry the real call's query parameters.
		if (HttpMethod.OPTIONS.matches(request.getMethod())) {
			return true;
		}

		String store = request.getParameter(MerchantStoreArgumentResolver.REQUEST_PARAMATER_STORE);
		if (StringUtils.isBlank(store)) {
			throw new RestApiException(ERROR_CODE, ERROR_MESSAGE);
		}
		return true;
	}

}
