package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Audit SEC-01: a password is checked only by the sign-in endpoints, which count attempts and lock
 * the account. HTTP Basic credentials, even the right ones, open nothing else, so they cannot be used
 * to guess passwords past the throttle.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class BasicAuthRefusedIntegrationTest extends ServicesTestSupport {

  private static final String STORE = "?store=" + Constants.DEFAULT_STORE;

  @Test
  void basicCredentialsOfTheSuperadminAreRefusedOnAPrivateEndpoint() {
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/profile",
        HttpMethod.GET, new HttpEntity<>(basic("admin@lylac-one.com", "password")), String.class);

    assertEquals(HttpStatus.UNAUTHORIZED, HttpStatus.valueOf(response.getStatusCode().value()));
    assertNull(response.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE),
        "no Basic challenge should be offered");
  }

  @Test
  void basicCredentialsAreRefusedOnAPrivateV2Endpoint() {
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v2/private/product/variation/unique" + STORE + "&code=basic",
        HttpMethod.GET, new HttpEntity<>(basic("admin@lylac-one.com", "password")), String.class);

    assertEquals(HttpStatus.UNAUTHORIZED, HttpStatus.valueOf(response.getStatusCode().value()));
  }

  @Test
  void basicCredentialsOfACustomerAreRefusedOnTheCustomerApi() {
    String email = "basic-refused@default.test";
    register(email, "Basic1pass");

    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/auth/customer/profile" + STORE,
        HttpMethod.GET, new HttpEntity<>(basic(email, "Basic1pass")), String.class);

    assertEquals(HttpStatus.UNAUTHORIZED, HttpStatus.valueOf(response.getStatusCode().value()));
  }

  @Test
  void theLegacyPrivateServicesRefuseBasicCredentials() {
    HttpHeaders headers = basic("admin@lylac-one.com", "password");
    headers.setContentType(MediaType.APPLICATION_JSON);
    ResponseEntity<String> response = testRestTemplate.exchange("/services/private/system/optin",
        HttpMethod.POST, new HttpEntity<>("{\"code\":\"basic\"}", headers), String.class);

    int status = response.getStatusCode().value();
    assertTrue(status == 401 || status == 403, "expected 401 or 403, got " + status);
  }

  @Test
  void theLegacyPrivateServicesRefuseAnAdminToken() {
    HttpHeaders headers = getHeader();
    ResponseEntity<String> response = testRestTemplate.exchange("/services/private/system/optin",
        HttpMethod.POST, new HttpEntity<>("{\"code\":\"token\"}", headers), String.class);

    int status = response.getStatusCode().value();
    assertTrue(status == 401 || status == 403, "expected 401 or 403, got " + status);
  }

  @Test
  void theTokenFromTheThrottledSignInStillWorks() {
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/profile",
        HttpMethod.GET, new HttpEntity<>(getHeader()), String.class);

    assertEquals(HttpStatus.OK, HttpStatus.valueOf(response.getStatusCode().value()));
  }

  private static HttpHeaders basic(String user, String password) {
    HttpHeaders headers = new HttpHeaders();
    headers.setBasicAuth(user, password);
    headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
    return headers;
  }

  private void register(String email, String password) {
    ResponseEntity<String> login = testRestTemplate.postForEntity("/api/v1/customer/login" + STORE,
        new HttpEntity<>(new AuthenticationRequest(email, password)), String.class);
    if (login.getStatusCode().is2xxSuccessful()) {
      return;
    }
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setPassword(password);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Basic");
    billing.setLastName("Refused");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(Constants.DEFAULT_STORE);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register" + STORE,
        new HttpEntity<>(customer, getHeader()), String.class);
    assertEquals(HttpStatus.OK, HttpStatus.valueOf(response.getStatusCode().value()), response.getBody());
  }
}
