package com.salesmanager.shop.store.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class PublicWriteThrottleTest {

	private Instant now = Instant.parse("2026-01-01T00:00:00Z");

	private final Clock clock = new Clock() {
		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}
	};

	@Test
	void callsPastTheLimitWaitUntilTheWindowEnds() {
		PublicWriteThrottle throttle = new PublicWriteThrottle(2, Duration.ofMinutes(15), clock);

		assertEquals(0, throttle.secondsToWait("a"));
		assertEquals(0, throttle.secondsToWait("a"));
		assertEquals(900, throttle.secondsToWait("a"));
		assertEquals(0, throttle.secondsToWait("another caller"));

		now = now.plus(Duration.ofMinutes(15));
		assertEquals(0, throttle.secondsToWait("a"));
	}
}
