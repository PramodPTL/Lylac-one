package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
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
import com.salesmanager.shop.store.security.AdminTokenUtil;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/** Admin tokens name the admin's store, and a token whose store is not the admin's is refused (ADR 0024). */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class AdminStoreClaimIntegrationTest extends ServicesTestSupport {

  private static final String ADMIN_PROFILE = "/api/v1/private/user/profile";
  private static final String ADMIN = "admin@lylac-one.com";

  @Inject
  private AdminTokenUtil adminTokens;

  @Test
  void signingInGivesATokenForTheAdminsStore() {
    assertEquals(STORE_A, adminTokens.getStoreFromToken(token(getHeader())));
    ensureStoreB();
    assertEquals(STORE_B, adminTokens.getStoreFromToken(token(storeBAdminHeader())));
    assertEquals(HttpStatus.OK, get(ADMIN_PROFILE, storeBAdminHeader()).getStatusCode());
  }

  @Test
  void aTokenWithoutAStoreIsRefused() {
    String token = adminTokens.generateToken(User.withUsername(ADMIN).password("x").build());
    assertEquals(HttpStatus.UNAUTHORIZED, get(ADMIN_PROFILE, bearer(token)).getStatusCode());
  }

  @Test
  void aTokenForAnotherStoreIsRefused() {
    String token = adminTokens.generateToken(User.withUsername(ADMIN).password("x").build(), STORE_B);
    assertEquals(HttpStatus.UNAUTHORIZED, get(ADMIN_PROFILE, bearer(token)).getStatusCode());

    String own = adminTokens.generateToken(User.withUsername(ADMIN).password("x").build(), STORE_A);
    assertEquals(HttpStatus.OK, get(ADMIN_PROFILE, bearer(own)).getStatusCode());
  }

  private ResponseEntity<String> get(String path, HttpHeaders headers) {
    return testRestTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
  }

  private static String token(HttpHeaders headers) {
    return headers.getFirst("Authorization").substring("Bearer ".length());
  }

  private static HttpHeaders bearer(String token) {
    HttpHeaders headers = new HttpHeaders();
    headers.set("Authorization", "Bearer " + token);
    return headers;
  }
}
