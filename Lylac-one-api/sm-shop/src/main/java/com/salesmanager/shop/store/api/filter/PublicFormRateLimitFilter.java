package com.salesmanager.shop.store.api.filter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.filter.CorsOriginPolicy;
import com.salesmanager.shop.store.security.RequestRateLimiter;
import com.salesmanager.shop.store.security.RequestRateLimiter.Limit;

/**
 * Audit GAP-10: limits how often one address can use the public forms that send e-mail or create
 * accounts. Over the limit the answer is 429 with Retry-After, before the request reaches its
 * handler. Limits and defaults are in {@link RequestRateLimiter}.
 *
 * <ul>
 * <li>Password reset requests (customer and admin): per address.</li>
 * <li>Customer registration and pharmacy signup: per address.</li>
 * <li>Contact forms (v1 and the deprecated v0 copy): per address and store.</li>
 * </ul>
 *
 * Runs after Spring Security (default filter order). The refusal carries the CORS headers of an
 * allowed origin, so the storefront can read the 429 instead of seeing a network error.
 */
@Component
public class PublicFormRateLimitFilter extends OncePerRequestFilter {

	private record Rule(String pattern, Limit limit, boolean perStore) {
	}

	private static final List<Rule> RULES = List.of(
			new Rule("/api/v*/customer/password/reset/request", Limit.PASSWORD_RESET, false),
			new Rule("/api/v*/user/password/reset/request", Limit.PASSWORD_RESET, false),
			new Rule("/api/v*/customer/register", Limit.SIGNUP, false),
			new Rule("/api/v*/store/signup", Limit.SIGNUP, false),
			new Rule("/api/v*/contact", Limit.CONTACT, true),
			new Rule("/services/public/{store}/contact", Limit.CONTACT, true));

	private final AntPathMatcher paths = new AntPathMatcher();
	private final RequestRateLimiter limiter;
	private final CorsOriginPolicy corsOriginPolicy;

	public PublicFormRateLimitFilter(RequestRateLimiter limiter, CorsOriginPolicy corsOriginPolicy) {
		this.limiter = limiter;
		this.corsOriginPolicy = corsOriginPolicy;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !"POST".equalsIgnoreCase(request.getMethod());
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String path = request.getRequestURI().substring(request.getContextPath().length());
		for (Rule rule : RULES) {
			if (!paths.match(rule.pattern(), path)) {
				continue;
			}
			String key = request.getRemoteAddr();
			if (rule.perStore()) {
				key = key + "|" + store(rule, path, request);
			}
			long retryAfter = limiter.tryAcquire(rule.limit(), key);
			if (retryAfter > 0) {
				refuse(request, response, retryAfter);
				return;
			}
			break;
		}
		chain.doFilter(request, response);
	}

	private String store(Rule rule, String path, HttpServletRequest request) {
		String code;
		if (rule.pattern().contains("{store}")) {
			Map<String, String> variables = paths.extractUriTemplateVariables(rule.pattern(), path);
			code = variables.get("store");
		} else {
			code = request.getParameter("store");
		}
		return StringUtils.isBlank(code) ? MerchantStore.DEFAULT_STORE : code.trim().toUpperCase();
	}

	private void refuse(HttpServletRequest request, HttpServletResponse response, long retryAfter) throws IOException {
		corsOriginPolicy.apply(request, response);
		response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
		response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write("{\"errorCode\":\"429\",\"message\":\"Too many requests, try again later\"}");
	}
}
