package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Audit SEC-03: a customer token stops working once the customer changes their password or signs
 * out, on every device, so a stolen token can be cut off. A token issued after the change works.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CustomerTokenRevocationIntegrationTest extends ServicesTestSupport {

  private static final String STORE = "?store=" + Constants.DEFAULT_STORE;

  @Test
  void anOldTokenIsRefusedAfterAPasswordChange() {
    String email = "revoke-pw@default.test";
    register(email, "Before1pass");
    HttpHeaders stolen = signIn(email, "Before1pass");
    HttpHeaders current = signIn(email, "Before1pass");
    assertEquals(HttpStatus.OK, profile(stolen), "works before the change");

    Map<String, String> body = new HashMap<>();
    body.put("username", email);
    body.put("current", "Before1pass");
    body.put("password", "After1pass");
    body.put("repeatPassword", "After1pass");
    ResponseEntity<String> changed = testRestTemplate.exchange("/api/v1/auth/customer/password" + STORE,
        HttpMethod.POST, new HttpEntity<>(body, current), String.class);
    assertEquals(HttpStatus.OK, status(changed), changed.getBody());

    assertEquals(HttpStatus.UNAUTHORIZED, profile(stolen), "the old token is refused");
    assertEquals(HttpStatus.UNAUTHORIZED, profile(current), "on every device");
    assertEquals(HttpStatus.UNAUTHORIZED, status(testRestTemplate.exchange("/api/v1/auth/customer/refresh",
        HttpMethod.GET, new HttpEntity<>(stolen), String.class)), "and cannot be refreshed");
    assertEquals(HttpStatus.OK, profile(signIn(email, "After1pass")), "a new token works");
  }

  @Test
  void anOldTokenIsRefusedAfterSignOut() {
    String email = "revoke-out@default.test";
    register(email, "Leave1pass");
    HttpHeaders token = signIn(email, "Leave1pass");
    assertEquals(HttpStatus.OK, profile(token));

    ResponseEntity<String> out = testRestTemplate.exchange("/api/v1/customer/logout", HttpMethod.POST,
        new HttpEntity<>(token), String.class);
    assertEquals(HttpStatus.NO_CONTENT, status(out));

    assertEquals(HttpStatus.UNAUTHORIZED, profile(token), "the signed-out token is refused");
    assertEquals(HttpStatus.OK, profile(signIn(email, "Leave1pass")), "signing in again works");
  }

  @Test
  void signOutWithoutATokenChangesNothing() {
    String email = "revoke-none@default.test";
    register(email, "Stay1pass");
    HttpHeaders token = signIn(email, "Stay1pass");

    ResponseEntity<String> out = testRestTemplate.exchange("/api/v1/customer/logout", HttpMethod.POST,
        new HttpEntity<>(new HttpHeaders()), String.class);
    assertEquals(HttpStatus.NO_CONTENT, status(out));

    assertEquals(HttpStatus.OK, profile(token));
  }

  private HttpStatus profile(HttpHeaders headers) {
    return status(testRestTemplate.exchange("/api/v1/auth/customer/profile" + STORE, HttpMethod.GET,
        new HttpEntity<>(headers), String.class));
  }

  private static HttpStatus status(ResponseEntity<?> response) {
    return HttpStatus.valueOf(response.getStatusCode().value());
  }

  private HttpHeaders signIn(String email, String password) {
    ResponseEntity<AuthenticationResponse> response = testRestTemplate.postForEntity(
        "/api/v1/customer/login" + STORE, new HttpEntity<>(new AuthenticationRequest(email, password)),
        AuthenticationResponse.class);
    assertEquals(HttpStatus.OK, status(response));
    HttpHeaders headers = new HttpHeaders();
    headers.set("Authorization", "Bearer " + response.getBody().getToken());
    return headers;
  }

  private void register(String email, String password) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setPassword(password);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Token");
    billing.setLastName("Holder");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(Constants.DEFAULT_STORE);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register" + STORE,
        new HttpEntity<>(customer, getHeader()), String.class);
    assertEquals(HttpStatus.OK, status(response), response.getBody());
  }
}
