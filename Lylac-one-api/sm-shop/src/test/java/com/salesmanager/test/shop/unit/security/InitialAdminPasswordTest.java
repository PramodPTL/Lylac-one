package com.salesmanager.test.shop.unit.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.salesmanager.shop.admin.security.InitialAdminPassword;

/**
 * QA-BUG-019: a new database got the superadmin admin@lylac-one.com with the password "password"
 * in every profile (reproduced on PostgreSQL with profile "postgres" only). Outside the dev
 * profile the first password now has to come from LYLAC_ADMIN_INITIAL_PASSWORD.
 */
class InitialAdminPasswordTest {

  @Test
  void outsideDevAPasswordMustBeConfigured() {
    assertThrows(IllegalStateException.class, () -> InitialAdminPassword.resolve(null, false));
    assertThrows(IllegalStateException.class, () -> InitialAdminPassword.resolve("  ", false));
  }

  @Test
  void outsideDevTheOldDefaultAndShortPasswordsAreRefused() {
    assertThrows(IllegalStateException.class, () -> InitialAdminPassword.resolve("password", false));
    assertThrows(IllegalStateException.class, () -> InitialAdminPassword.resolve("Short1", false));
  }

  @Test
  void aConfiguredPasswordIsUsedInEveryProfile() {
    assertEquals("Strong-initial-9", InitialAdminPassword.resolve("Strong-initial-9", false));
    assertEquals("Strong-initial-9", InitialAdminPassword.resolve("Strong-initial-9", true));
  }

  @Test
  void localDevelopmentKeepsTheKnownPassword() {
    assertEquals("password", InitialAdminPassword.resolve(null, true));
  }
}
