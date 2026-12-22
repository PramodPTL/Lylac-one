package com.salesmanager.shop.store.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import io.jsonwebtoken.JwtException;

/** Customer and admin tokens can't stand in for each other, and old-default tokens fail (ADR 0015). */
class TokenUtilRealmTest {

  private CustomerTokenUtil customerTokens;
  private AdminTokenUtil adminTokens;
  private final UserDetails someone = User.withUsername("someone@example.com").password("x").build();

  @BeforeEach
  void setUp() {
    JwtSecrets secrets = new JwtSecrets("c".repeat(64), "a".repeat(64), false);
    customerTokens = new CustomerTokenUtil(secrets);
    adminTokens = new AdminTokenUtil(secrets);
    ReflectionTestUtils.setField(customerTokens, "expiration", 600L);
    ReflectionTestUtils.setField(adminTokens, "expiration", 600L);
  }

  @Test
  void eachRoleReadsItsOwnTokens() {
    assertEquals("someone@example.com", customerTokens.getUsernameFromToken(customerTokens.generateToken(someone)));
    assertEquals("someone@example.com", adminTokens.getUsernameFromToken(adminTokens.generateToken(someone)));
    assertEquals(CustomerTokenUtil.AUDIENCE, customerTokens.getAudienceFromToken(customerTokens.generateToken(someone)));
  }

  @Test
  void aCustomerTokenIsNotAnAdminToken() {
    String customerToken = customerTokens.generateToken(someone);
    assertThrows(JwtException.class, () -> adminTokens.getUsernameFromToken(customerToken));
  }

  @Test
  void anAdminTokenIsNotACustomerToken() {
    String adminToken = adminTokens.generateToken(someone);
    assertThrows(JwtException.class, () -> customerTokens.getUsernameFromToken(adminToken));
  }

  @Test
  void aTokenSignedWithTheOldDefaultIsRejected() {
    String forged = HandSignedTokens.oldDefaultAdminToken();
    assertThrows(JwtException.class, () -> adminTokens.getUsernameFromToken(forged));
    assertThrows(JwtException.class, () -> customerTokens.getUsernameFromToken(forged));
  }

  /** Tokens signed by jjwt 0.8 before the library update keep working until they expire. */
  @Test
  void aTokenIssuedBeforeTheLibraryUpdateStillWorks() {
    long now = System.currentTimeMillis() / 1000;
    String adminSecret = Base64.getEncoder().encodeToString("a".repeat(64).getBytes(StandardCharsets.UTF_8));
    String issuedByOldLibrary = HandSignedTokens.hs512("someone@example.com", AdminTokenUtil.AUDIENCE, adminSecret, now, now + 600);
    assertEquals("someone@example.com", adminTokens.getUsernameFromToken(issuedByOldLibrary));
    assertEquals(AdminTokenUtil.AUDIENCE, adminTokens.getAudienceFromToken(issuedByOldLibrary));
  }

  /** New and refreshed tokens still write the audience as one string, as before the update. */
  @Test
  void theAudienceStaysAPlainString() {
    String token = customerTokens.generateToken(someone);
    String refreshed = customerTokens.refreshToken(token);
    for (String t : new String[] {token, refreshed}) {
      String payload = new String(Base64.getUrlDecoder().decode(t.split("\\.")[1]), StandardCharsets.UTF_8);
      assertTrue(payload.contains("\"aud\":\"" + CustomerTokenUtil.AUDIENCE + "\""), payload);
    }
    assertEquals("someone@example.com", customerTokens.getUsernameFromToken(refreshed));
  }
}
