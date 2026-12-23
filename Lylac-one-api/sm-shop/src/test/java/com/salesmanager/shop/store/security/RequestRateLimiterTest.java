package com.salesmanager.shop.store.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import com.salesmanager.shop.store.security.RequestRateLimiter.Limit;

/** Audit GAP-10: each key gets its configured number of requests per window, then waits. */
class RequestRateLimiterTest {

  private static final class MovableClock extends Clock {
    Instant now = Instant.parse("2026-12-23T10:00:00Z");
    @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(java.time.ZoneId zone) { return this; }
    @Override public Instant instant() { return now; }
  }

  private static MockEnvironment contactLimit(int max, int minutes) {
    return new MockEnvironment()
        .withProperty("lylac.ratelimit.contact.max-requests", Integer.toString(max))
        .withProperty("lylac.ratelimit.contact.window-minutes", Integer.toString(minutes));
  }

  @Test
  void theRequestOverTheLimitWaitsForTheWindowToEnd() {
    MovableClock clock = new MovableClock();
    RequestRateLimiter limiter = new RequestRateLimiter(contactLimit(3, 15), clock);
    for (int i = 0; i < 3; i++) {
      assertEquals(0, limiter.tryAcquire(Limit.CONTACT, "a"));
    }
    clock.now = clock.now.plus(Duration.ofMinutes(5));
    assertEquals(600, limiter.tryAcquire(Limit.CONTACT, "a"));
    clock.now = clock.now.plus(Duration.ofMinutes(10));
    assertEquals(0, limiter.tryAcquire(Limit.CONTACT, "a"));
  }

  @Test
  void keysAndLimitsAreCountedApart() {
    RequestRateLimiter limiter = new RequestRateLimiter(contactLimit(1, 15), new MovableClock());
    assertEquals(0, limiter.tryAcquire(Limit.CONTACT, "a"));
    assertTrue(limiter.tryAcquire(Limit.CONTACT, "a") > 0);
    assertEquals(0, limiter.tryAcquire(Limit.CONTACT, "b"));
    assertEquals(0, limiter.tryAcquire(Limit.SIGNUP, "a"));
  }

  @Test
  void refusedRequestsDoNotExtendTheWait() {
    MovableClock clock = new MovableClock();
    RequestRateLimiter limiter = new RequestRateLimiter(contactLimit(1, 15), clock);
    limiter.tryAcquire(Limit.CONTACT, "a");
    for (int i = 0; i < 20; i++) {
      assertTrue(limiter.tryAcquire(Limit.CONTACT, "a") > 0);
    }
    clock.now = clock.now.plus(Duration.ofMinutes(15));
    assertEquals(0, limiter.tryAcquire(Limit.CONTACT, "a"));
  }

  @Test
  void theDefaultsApplyWithoutSettings() {
    RequestRateLimiter limiter = new RequestRateLimiter(new MockEnvironment(), new MovableClock());
    for (int i = 0; i < 5; i++) {
      assertEquals(0, limiter.tryAcquire(Limit.PASSWORD_RESET, "a"));
    }
    assertEquals(900, limiter.tryAcquire(Limit.PASSWORD_RESET, "a"));
  }
}
