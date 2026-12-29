package com.salesmanager.shop.filter;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Lylac-One: decides which browser origins may call the API across origins.
 *
 * <p>Replaces the Shopizer behaviour of echoing any request {@code Origin} back with
 * {@code Access-Control-Allow-Credentials: true}. Only origins listed in
 * {@code lylac.cors.allowed-origins} (comma separated, for example the storefront and the admin)
 * get CORS headers; any other origin gets none, so the browser blocks the response.
 */
@Component
public class CorsOriginPolicy {

	static final String ALLOWED_METHODS = "POST, GET, PUT, OPTIONS, DELETE, PATCH";
	/** Request headers a browser page may send; X-Lylac-Branch is the branch chosen in the ERP. */
	static final String ALLOWED_HEADERS = "X-Auth-Token, Content-Type, Authorization, Cache-Control, X-Requested-With, X-Session, X-CSRF-Token, X-Lylac-Branch";

	/** Response headers a browser page may read: list totals (ADR 0050) and download names. */
	static final String EXPOSED_HEADERS = "X-Total-Count, Content-Disposition";

	private final Set<String> allowedOrigins;

	static final String PROPERTY = "lylac.cors.allowed-origins";

	/**
	 * Reads the list from the Environment: the legacy PropertyPlaceholderConfigurer of
	 * shopizer-core-config.xml only knows its own properties files, so an {@code @Value} with a
	 * default would always resolve to the default.
	 */
	@Autowired
	public CorsOriginPolicy(Environment environment) {
		this(environment.getProperty(PROPERTY, ""));
	}

	public CorsOriginPolicy(String allowedOrigins) {
		this.allowedOrigins = parse(allowedOrigins);
	}

	private static Set<String> parse(String value) {
		if (StringUtils.isBlank(value)) {
			return Collections.emptySet();
		}
		return Arrays.stream(value.split(","))
				.map(CorsOriginPolicy::normalize)
				.filter(StringUtils::isNotBlank)
				.collect(Collectors.toCollection(LinkedHashSet::new));
	}

	private static String normalize(String origin) {
		String trimmed = StringUtils.trimToEmpty(origin);
		while (trimmed.endsWith("/")) {
			trimmed = trimmed.substring(0, trimmed.length() - 1);
		}
		return trimmed.toLowerCase(Locale.ROOT);
	}

	/** True when the origin is on the allow-list. A blank origin or {@code null} is never allowed. */
	public boolean isAllowed(String origin) {
		if (StringUtils.isBlank(origin) || "*".equals(origin.trim())) {
			return false;
		}
		return allowedOrigins.contains(normalize(origin));
	}

	public Set<String> getAllowedOrigins() {
		return Collections.unmodifiableSet(allowedOrigins);
	}

	/**
	 * Adds the CORS response headers when the request's {@code Origin} is allowed. Requests without
	 * an {@code Origin} header (same-origin or non-browser clients) and requests from other origins
	 * get no CORS headers.
	 */
	public void apply(HttpServletRequest request, HttpServletResponse response) {
		if (response.getHeaders("Vary").stream().noneMatch(v -> v.contains("Origin"))) {
			response.addHeader("Vary", "Origin");
		}
		String origin = request.getHeader("Origin");
		if (!isAllowed(origin)) {
			return;
		}
		response.setHeader("Access-Control-Allow-Origin", origin.trim());
		response.setHeader("Access-Control-Allow-Methods", ALLOWED_METHODS);
		response.setHeader("Access-Control-Allow-Headers", ALLOWED_HEADERS);
		response.setHeader("Access-Control-Allow-Credentials", "true");
		response.setHeader("Access-Control-Expose-Headers", EXPOSED_HEADERS);
	}
}
