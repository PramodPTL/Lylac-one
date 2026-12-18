package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Date;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.User;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.store.security.CustomerTokenUtil;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;

/** Admin routes refuse forged and customer tokens with 401, not a server error (ADR 0015). */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class TokenSecretsIntegrationTest extends ServicesTestSupport {

  private static final String ADMIN_PROFILE = "/api/v1/private/user/profile";

  @Inject
  private TestRestTemplate testRestTemplate;

  @Inject
  private CustomerTokenUtil customerTokens;

  @Test
  void aRealAdminTokenStillWorks() {
    assertEquals(HttpStatus.OK, get(ADMIN_PROFILE, getHeader()).getStatusCode());
  }

  @Test
  void aTokenSignedWithTheOldDefaultIsRefused() {
    String forged = Jwts.builder().setSubject("admin@shopizer.com").setAudience("api")
        .setIssuedAt(new Date()).setExpiration(new Date(System.currentTimeMillis() + 600_000))
        .signWith(SignatureAlgorithm.HS512, "aSecret").compact();
    assertEquals(HttpStatus.UNAUTHORIZED, get(ADMIN_PROFILE, bearer(forged)).getStatusCode());
  }

  @Test
  void aCustomerTokenIsRefusedOnAnAdminRoute() {
    String customerToken = customerTokens.generateToken(
        User.withUsername("admin@shopizer.com").password("x").build());
    assertEquals(HttpStatus.UNAUTHORIZED, get(ADMIN_PROFILE, bearer(customerToken)).getStatusCode());
  }

  private ResponseEntity<String> get(String path, HttpHeaders headers) {
    return testRestTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
  }

  private static HttpHeaders bearer(String token) {
    HttpHeaders headers = new HttpHeaders();
    headers.set("Authorization", "Bearer " + token);
    return headers;
  }
}
