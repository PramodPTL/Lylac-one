package com.salesmanager.shop.store.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * Limits repeated wrong passwords on the sign-in endpoints (QA-BUG-018). After
 * {@code lylac.signin.max-failures} wrong passwords (default 5) for one account from one address
 * within {@code lylac.signin.lock-minutes} (default 15), sign-in answers 429 for that many
 * minutes, even with the right password. A successful sign-in clears the count.
 *
 * The counts live in this process's memory: they reset on restart and are not shared between
 * instances, so a deployment with several instances needs a shared store or a limit at the proxy.
 */
@Component
public class SignInThrottle {

	private static final class Attempts {
		int failures;
		Instant windowStart;
		Instant lockedUntil;
	}

	private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
	private final int maxFailures;
	private final Duration lock;
	private final Clock clock;

	@org.springframework.beans.factory.annotation.Autowired
	public SignInThrottle(Environment environment) {
		this(environment.getProperty("lylac.signin.max-failures", Integer.class, 5),
				Duration.ofMinutes(environment.getProperty("lylac.signin.lock-minutes", Integer.class, 15)),
				Clock.systemUTC());
	}

	SignInThrottle(int maxFailures, Duration lock, Clock clock) {
		this.maxFailures = maxFailures;
		this.lock = lock;
		this.clock = clock;
	}

	public static String key(String kind, String username, HttpServletRequest request) {
		String user = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
		return kind + "|" + user + "|" + request.getRemoteAddr();
	}

	/** A 429 answer while the key is locked, otherwise null. */
	public ResponseEntity<String> refusal(String key) {
		Attempts a = attempts.get(key);
		if (a == null || a.lockedUntil == null) {
			return null;
		}
		Instant now = clock.instant();
		if (!now.isBefore(a.lockedUntil)) {
			attempts.remove(key, a);
			return null;
		}
		long seconds = Math.max(1, Duration.between(now, a.lockedUntil).getSeconds());
		return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
				.header(HttpHeaders.RETRY_AFTER, Long.toString(seconds))
				.body("{\"message\":\"Too many sign-in attempts, try again later\"}");
	}

	public void failed(String key) {
		Instant now = clock.instant();
		attempts.compute(key, (k, a) -> {
			if (a == null || a.windowStart == null || now.isAfter(a.windowStart.plus(lock))) {
				a = new Attempts();
				a.windowStart = now;
			}
			a.failures++;
			if (a.failures >= maxFailures) {
				a.lockedUntil = now.plus(lock);
			}
			return a;
		});
	}

	public void succeeded(String key) {
		attempts.remove(key);
	}
}
