package com.salesmanager.shop.store.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Counts requests per key in fixed windows, for the public forms that send e-mail or create
 * accounts (audit GAP-10). Each {@link Limit} has a maximum number of requests per window,
 * read from {@code lylac.ratelimit.<name>.max-requests} and
 * {@code lylac.ratelimit.<name>.window-minutes}.
 *
 * Like {@link SignInThrottle}, the counts live in this process's memory: they reset on restart and
 * are not shared between instances, so a deployment with several instances needs a shared store or
 * a limit at the proxy. Keys use the request's remote address; behind a proxy that does not pass the
 * client address on, every client would share one count.
 */
@Component
public class RequestRateLimiter {

	/** The limited request groups and their defaults. */
	public enum Limit {
		/** Password reset requests (customer and admin): each one e-mails a link. */
		PASSWORD_RESET("password-reset", 5, 15),
		/** Customer registration and pharmacy signup. */
		SIGNUP("signup", 10, 60),
		/** Contact forms, which e-mail the pharmacy; counted per store. */
		CONTACT("contact", 5, 60);

		private final String property;
		private final int defaultMax;
		private final int defaultWindowMinutes;

		Limit(String property, int defaultMax, int defaultWindowMinutes) {
			this.property = property;
			this.defaultMax = defaultMax;
			this.defaultWindowMinutes = defaultWindowMinutes;
		}

		public String property() {
			return property;
		}
	}

	private record Rule(int max, Duration window) {
	}

	private static final class Window {
		Instant start;
		int count;
	}

	/** Above this many keys, expired windows are dropped so the map cannot grow without end. */
	private static final int PURGE_ABOVE = 10_000;

	private final Map<Limit, Rule> rules = new ConcurrentHashMap<>();
	private final Map<String, Window> windows = new ConcurrentHashMap<>();
	private final Environment environment;
	private final Clock clock;

	@Autowired
	public RequestRateLimiter(Environment environment) {
		this(environment, Clock.systemUTC());
	}

	RequestRateLimiter(Environment environment, Clock clock) {
		this.environment = environment;
		this.clock = clock;
		restoreConfiguredLimits();
	}

	/** Sets every limit back to its configured value (or default). */
	public void restoreConfiguredLimits() {
		for (Limit limit : Limit.values()) {
			String prefix = "lylac.ratelimit." + limit.property + ".";
			int max = environment.getProperty(prefix + "max-requests", Integer.class, limit.defaultMax);
			int minutes = environment.getProperty(prefix + "window-minutes", Integer.class, limit.defaultWindowMinutes);
			rules.put(limit, new Rule(Math.max(1, max), Duration.ofMinutes(Math.max(1, minutes))));
		}
	}

	/**
	 * Counts one request for the key. Returns 0 when it is allowed, otherwise the seconds until the
	 * window ends (at least 1); a refused request is not counted.
	 */
	public long tryAcquire(Limit limit, String key) {
		Rule rule = rules.get(limit);
		Instant now = clock.instant();
		long[] retryAfter = {0};
		windows.compute(limit.name() + "|" + key, (k, w) -> {
			if (w == null || !now.isBefore(w.start.plus(rule.window()))) {
				w = new Window();
				w.start = now;
			}
			if (w.count >= rule.max()) {
				retryAfter[0] = Math.max(1, Duration.between(now, w.start.plus(rule.window())).getSeconds());
			} else {
				w.count++;
			}
			return w;
		});
		if (windows.size() > PURGE_ABOVE) {
			purge(now);
		}
		return retryAfter[0];
	}

	/**
	 * Replaces a limit while the application runs, for operations and tests. The counts already
	 * made are kept.
	 */
	public void setLimit(Limit limit, int maxRequests, Duration window) {
		rules.put(limit, new Rule(Math.max(1, maxRequests), window));
	}

	/** Forgets every count, for operations and tests. */
	public void clear() {
		windows.clear();
	}

	private void purge(Instant now) {
		windows.entrySet().removeIf(e -> {
			String name = e.getKey().substring(0, e.getKey().indexOf('|'));
			Rule rule = rules.get(Limit.valueOf(name));
			return !now.isBefore(e.getValue().start.plus(rule.window()));
		});
	}
}
