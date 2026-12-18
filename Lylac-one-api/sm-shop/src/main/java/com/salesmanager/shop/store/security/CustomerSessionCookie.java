package com.salesmanager.shop.store.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import java.util.Set;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Lylac-One (ADR 0024): the customer session as an httpOnly cookie, for browsers that ask for it.
 *
 * <p>A client asks with the header {@code X-Session: cookie} on sign-in, sign-up or refresh. The
 * token then goes into the cookie {@value #NAME} ({@code HttpOnly}, {@code SameSite=Lax},
 * {@code Path=/api}, {@code Secure} unless turned off for local http) and not into the response
 * body; the body carries a CSRF token instead. Every customer call that changes data must send
 * that CSRF token in {@value #CSRF_HEADER}. The CSRF token is a hash of the session token, so it
 * changes with every new token and needs nothing stored on the server.
 *
 * <p>Clients that send {@code Authorization: Bearer} keep working as before.
 */
@Component
public class CustomerSessionCookie {

	public static final String NAME = "lylac_session";
	public static final String MODE_HEADER = "X-Session";
	public static final String CSRF_HEADER = "X-CSRF-Token";
	/** Request attribute holding the cookie's token once the filter has checked it. */
	public static final String TOKEN_ATTRIBUTE = CustomerSessionCookie.class.getName() + ".token";

	static final String DOMAIN_PROPERTY = "lylac.session.cookie.domain";
	static final String SECURE_PROPERTY = "lylac.session.cookie.secure";

	private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

	private final String domain;
	private final boolean secure;

	/**
	 * Reads the settings from the Environment, as {@link com.salesmanager.shop.filter.CorsOriginPolicy}
	 * does. A blank domain keeps the cookie on the API's own host.
	 */
	@Autowired
	public CustomerSessionCookie(Environment environment) {
		this(environment.getProperty(DOMAIN_PROPERTY, ""),
				Boolean.parseBoolean(environment.getProperty(SECURE_PROPERTY, "true")));
	}

	public CustomerSessionCookie(String domain, boolean secure) {
		this.domain = StringUtils.trimToNull(domain);
		this.secure = secure;
	}

	/** True when the client asked for the cookie session. */
	public boolean requested(HttpServletRequest request) {
		return "cookie".equalsIgnoreCase(StringUtils.trimToEmpty(request.getHeader(MODE_HEADER)));
	}

	/** Puts the token in the cookie until the token expires, and returns the CSRF token for it. */
	public String issue(HttpServletResponse response, String token, Date expires) {
		long seconds = expires == null ? -1
				: Math.max(0, (expires.getTime() - System.currentTimeMillis()) / 1000);
		response.addHeader(HttpHeaders.SET_COOKIE, cookie(token, Duration.ofSeconds(seconds)).toString());
		return csrfFor(token);
	}

	/** Removes the cookie from the browser. */
	public void clear(HttpServletResponse response) {
		response.addHeader(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString());
	}

	private ResponseCookie cookie(String value, Duration maxAge) {
		ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(NAME, value)
				.httpOnly(true)
				.secure(secure)
				.sameSite("Lax")
				.path("/api");
		if (!maxAge.isNegative()) {
			builder.maxAge(maxAge);
		}
		if (domain != null) {
			builder.domain(domain);
		}
		return builder.build();
	}

	/** The token in the request's cookie, or null. */
	public String token(HttpServletRequest request) {
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return null;
		}
		for (Cookie cookie : cookies) {
			if (NAME.equals(cookie.getName()) && StringUtils.isNotBlank(cookie.getValue())) {
				return cookie.getValue();
			}
		}
		return null;
	}

	/** True when the request only reads, so it needs no CSRF token. */
	public static boolean safeMethod(HttpServletRequest request) {
		return SAFE_METHODS.contains(request.getMethod().toUpperCase());
	}

	/** True when the request's CSRF header belongs to this session token. */
	public boolean csrfMatches(HttpServletRequest request, String token) {
		String sent = request.getHeader(CSRF_HEADER);
		if (StringUtils.isBlank(sent) || token == null) {
			return false;
		}
		return MessageDigest.isEqual(sent.trim().getBytes(StandardCharsets.UTF_8),
				csrfFor(token).getBytes(StandardCharsets.UTF_8));
	}

	/** The CSRF token that goes with a session token. */
	public static String csrfFor(String token) {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256")
					.digest(("lylac-csrf:" + token).getBytes(StandardCharsets.UTF_8));
			return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 is not available", e);
		}
	}

	/** The token the filter accepted from the cookie for this request, or null. */
	public static String acceptedToken(HttpServletRequest request) {
		Object value = request.getAttribute(TOKEN_ATTRIBUTE);
		return value instanceof String ? (String) value : null;
	}
}
