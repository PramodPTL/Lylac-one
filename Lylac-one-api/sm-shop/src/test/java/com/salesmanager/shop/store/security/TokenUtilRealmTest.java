package com.salesmanager.shop.store.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Date;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;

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
    String forged = Jwts.builder().setSubject("admin@shopizer.com").setAudience("api")
        .setIssuedAt(new Date()).setExpiration(new Date(System.currentTimeMillis() + 600_000))
        .signWith(SignatureAlgorithm.HS512, "aSecret").compact();
    assertThrows(JwtException.class, () -> adminTokens.getUsernameFromToken(forged));
    assertThrows(JwtException.class, () -> customerTokens.getUsernameFromToken(forged));
  }
}
