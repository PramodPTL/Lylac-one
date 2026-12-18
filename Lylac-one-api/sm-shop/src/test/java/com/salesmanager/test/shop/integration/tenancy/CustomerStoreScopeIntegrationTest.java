package com.salesmanager.test.shop.integration.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Customer token refresh works with the usual "Bearer" header (plan module 1.5). Customer
 * routes (/auth/**) were limited to the account's own store in module 1.5; since module 3.3 one
 * account works at every store (ADR 0017), so the same token reads the profile at either store.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class CustomerStoreScopeIntegrationTest extends ServicesTestSupport {

  private static final String CUSTOMER = "shopper@storeb.test";
  private static final String PASSWORD = "Shopper1pass";
  private static final String PROFILE = "/api/v1/auth/customer/profile?store=";
  private static final String CUSTOMER_REFRESH = "/api/v1/auth/customer/refresh";
  private static final String ADMIN_REFRESH = "/api/v1/auth/refresh";

  @BeforeEach
  void storeBHasACustomer() {
    ensureStoreB();
    if (login() != HttpStatus.OK) {
      register();
    }
  }

  @Test
  void customerReadsOwnProfileInOwnStore() {
    assertEquals(HttpStatus.OK, get(PROFILE + STORE_B, customerHeader()).getStatusCode());
  }

  @Test
  void customerUsesTheSameAccountAtAnotherStore() {
    ResponseEntity<String> response = get(PROFILE + STORE_A, customerHeader());
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    assertEquals(true, response.getBody().contains(CUSTOMER), response.getBody());
  }

  @Test
  void customerRefreshReturnsAWorkingToken() {
    ResponseEntity<AuthenticationResponse> response = testRestTemplate.exchange(CUSTOMER_REFRESH,
        HttpMethod.GET, new HttpEntity<>(customerHeader()), AuthenticationResponse.class);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody().getToken());
    assertEquals(HttpStatus.OK,
        get(PROFILE + STORE_B, bearer(response.getBody().getToken())).getStatusCode());
  }

  @Test
  void customerRefreshWithAGarbageTokenIsRefused() {
    assertEquals(HttpStatus.UNAUTHORIZED, get(CUSTOMER_REFRESH, bearer("not-a-token")).getStatusCode());
  }

  @Test
  void adminRefreshStillWorks() {
    assertEquals(HttpStatus.OK, get(ADMIN_REFRESH, getHeader()).getStatusCode());
  }

  @Test
  void adminRefreshRefusesACustomerToken() {
    assertEquals(HttpStatus.UNAUTHORIZED, get(ADMIN_REFRESH, customerHeader()).getStatusCode());
  }

  private HttpStatus login() {
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/login?store=" + STORE_B,
        new HttpEntity<>(new AuthenticationRequest(CUSTOMER, PASSWORD)), String.class);
    return HttpStatus.valueOf(response.getStatusCode().value());
  }

  private void register() {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(CUSTOMER);
    customer.setPassword(PASSWORD);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Store");
    billing.setLastName("Shopper");
    billing.setCountry("BE");
    customer.setBilling(billing);
    customer.setStoreCode(STORE_B);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_B,
        new HttpEntity<>(customer, getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private HttpHeaders customerHeader() {
    ResponseEntity<AuthenticationResponse> response = testRestTemplate.postForEntity(
        "/api/v1/customer/login?store=" + STORE_B,
        new HttpEntity<>(new AuthenticationRequest(CUSTOMER, PASSWORD)), AuthenticationResponse.class);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    return bearer(response.getBody().getToken());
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
