package com.salesmanager.shop.store.security;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Limits how often one address may call a public route that creates an account, sends mail or
 * saves a visitor's request
 * (ADR 0040): {@code lylac.public-writes.max} calls (default 10) per route in
 * {@code lylac.public-writes.window-minutes} (default 15), then 429.
 *
 * As with {@link SignInThrottle}, the counts live in this process's memory. Behind a reverse proxy
 * set {@code server.forward-headers-strategy}, or every caller shares the proxy's address.
 */
@Component
public class PublicWriteThrottle implements HandlerInterceptor {

	public static final String[] PATHS = { "/api/v1/customer/register", "/api/v1/customer/password/reset/request",
			"/api/v1/user/password/reset/request", "/api/v1/store/signup", "/api/v1/contact",
			"/services/public/*/contact", "/api/v1/leads", "/api/v1/support/tickets", "/api/v1/support/tickets/lookup" };

	/** Above this many keys, finished windows are dropped. */
	private static final int SWEEP_AT = 10_000;

	private record Window(Instant start, int calls) {
	}

	private final Map<String, Window> windows = new ConcurrentHashMap<>();
	private final int max;
	private final Duration length;
	private final Clock clock;

	@org.springframework.beans.factory.annotation.Autowired
	public PublicWriteThrottle(Environment environment) {
		this(environment.getProperty("lylac.public-writes.max", Integer.class, 10),
				Duration.ofMinutes(environment.getProperty("lylac.public-writes.window-minutes", Integer.class, 15)),
				Clock.systemUTC());
	}

	PublicWriteThrottle(int max, Duration length, Clock clock) {
		this.max = max;
		this.length = length;
		this.clock = clock;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
			throws IOException {
		if (!"POST".equals(request.getMethod())) {
			return true;
		}
		long wait = secondsToWait(request.getRequestURI() + "|" + request.getRemoteAddr());
		if (wait == 0) {
			return true;
		}
		response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
		response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(wait));
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.getWriter().write("{\"message\":\"Too many requests, try again later\"}");
		return false;
	}

	/** Counts one call: 0 when it may go on, otherwise the seconds until the window ends. */
	long secondsToWait(String key) {
		Instant now = clock.instant();
		if (windows.size() > SWEEP_AT) {
			windows.values().removeIf(window -> !now.isBefore(window.start().plus(length)));
		}
		Window window = windows.compute(key, (k, old) -> old == null || !now.isBefore(old.start().plus(length))
				? new Window(now, 1) : new Window(old.start(), Math.min(old.calls(), max) + 1));
		return window.calls() <= max ? 0 : Math.max(1, Duration.between(now, window.start().plus(length)).getSeconds());
	}
}
