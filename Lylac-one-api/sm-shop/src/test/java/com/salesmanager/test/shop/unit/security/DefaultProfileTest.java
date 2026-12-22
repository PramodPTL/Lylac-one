package com.salesmanager.test.shop.unit.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.InputStream;
import java.util.Arrays;
import java.util.Properties;

import org.junit.jupiter.api.Test;

/**
 * QA-BUG-020: with no profile set, the server ran as "postgres,dev", and dev replaces missing JWT
 * secrets with random ones and keeps the known first admin password. A deployment that forgets
 * SPRING_PROFILES_ACTIVE must not silently run as dev, so dev is no longer a default profile.
 */
class DefaultProfileTest {

  @Test
  void devIsNotADefaultProfile() throws Exception {
    Properties properties = new Properties();
    try (InputStream in = getClass().getClassLoader().getResourceAsStream("application.properties")) {
      assertNotNull(in, "application.properties on the classpath");
      properties.load(in);
    }
    String defaults = properties.getProperty("spring.profiles.default", "");
    assertFalse(Arrays.stream(defaults.split(",")).map(String::trim).anyMatch("dev"::equals),
        "spring.profiles.default=" + defaults);
  }
}
