package com.salesmanager.shop.store.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

/** QA-BUG-018: the lock lasts the configured time and then lifts by itself. */
class SignInThrottleTest {

  private static final class MovableClock extends Clock {
    Instant now = Instant.parse("2026-12-22T10:00:00Z");
    @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(java.time.ZoneId zone) { return this; }
    @Override public Instant instant() { return now; }
  }

  @Test
  void theLockLiftsAfterItsTime() {
    MovableClock clock = new MovableClock();
    SignInThrottle throttle = new SignInThrottle(3, Duration.ofMinutes(15), clock);
    for (int i = 0; i < 3; i++) {
      throttle.failed("k");
    }
    assertNotNull(throttle.refusal("k"));
    assertEquals("900", throttle.refusal("k").getHeaders().getFirst("Retry-After"));
    clock.now = clock.now.plus(Duration.ofMinutes(15));
    assertNull(throttle.refusal("k"));
  }

  @Test
  void mistakesSpreadBeyondTheWindowDoNotAddUp() {
    MovableClock clock = new MovableClock();
    SignInThrottle throttle = new SignInThrottle(3, Duration.ofMinutes(15), clock);
    throttle.failed("k");
    throttle.failed("k");
    clock.now = clock.now.plus(Duration.ofMinutes(16));
    throttle.failed("k");
    assertNull(throttle.refusal("k"));
  }
}
