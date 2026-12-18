package com.salesmanager.shop.store.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;


class JwtSecretsTest {

  private static final String CUSTOMER = "c".repeat(64);
  private static final String ADMIN = "a".repeat(64);

  @Test
  void acceptsTwoDifferentLongSecrets() {
    JwtSecrets secrets = new JwtSecrets(CUSTOMER, ADMIN, false);
    assertTrue(Arrays.equals(CUSTOMER.getBytes(StandardCharsets.UTF_8), secrets.customerSecret()));
    assertTrue(Arrays.equals(ADMIN.getBytes(StandardCharsets.UTF_8), secrets.adminSecret()));
  }

  @Test
  void outsideDevFailsWhenASecretIsMissing() {
    IllegalStateException e = assertThrows(IllegalStateException.class, () -> new JwtSecrets("", ADMIN, false));
    assertTrue(e.getMessage().contains(JwtSecrets.CUSTOMER_PROPERTY));
    assertThrows(IllegalStateException.class, () -> new JwtSecrets(CUSTOMER, null, false));
  }

  @Test
  void outsideDevFailsOnTheOldDefaultOrAShortSecret() {
    assertThrows(IllegalStateException.class, () -> new JwtSecrets("aSecret", ADMIN, false));
    assertThrows(IllegalStateException.class, () -> new JwtSecrets("x".repeat(63), ADMIN, false));
  }

  @Test
  void failsWhenBothRolesShareASecret() {
    assertThrows(IllegalStateException.class, () -> new JwtSecrets(CUSTOMER, CUSTOMER, false));
  }

  @Test
  void devUsesARandomSecretForAnUnusableOne() {
    JwtSecrets secrets = new JwtSecrets("aSecret", "", true);
    assertEquals(JwtSecrets.MIN_BYTES, secrets.customerSecret().length);
    assertFalse(Arrays.equals(secrets.customerSecret(), secrets.adminSecret()));
    assertFalse(Arrays.equals("aSecret".getBytes(StandardCharsets.UTF_8), secrets.customerSecret()));
  }

  @Test
  void devKeepsAUsableConfiguredSecret() {
    JwtSecrets secrets = new JwtSecrets(CUSTOMER, ADMIN, true);
    assertTrue(Arrays.equals(CUSTOMER.getBytes(StandardCharsets.UTF_8), secrets.customerSecret()));
  }

  @Test
  void describesEachProblem() {
    assertEquals("is not set", JwtSecrets.problemWith("  "));
    assertEquals("is the old committed default", JwtSecrets.problemWith("aSecret"));
    assertEquals("is shorter than 64 bytes", JwtSecrets.problemWith("short"));
    assertNull(JwtSecrets.problemWith(CUSTOMER));
  }
}
