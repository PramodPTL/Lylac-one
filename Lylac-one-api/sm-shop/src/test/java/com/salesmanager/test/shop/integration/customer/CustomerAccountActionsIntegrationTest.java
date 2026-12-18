package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * The account actions the storefront wires up in plan module 2.2: change password, save
 * profile, delete account. Each customer is created by the test that uses it.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class CustomerAccountActionsIntegrationTest extends ServicesTestSupport {

  private static final String STORE = "?store=" + Constants.DEFAULT_STORE;

  @Autowired
  private CustomerService customerService;

  @Test
  void customerChangesOwnPassword() {
    register("pw-own@default.test", "Before1pass");
    HttpHeaders alice = signIn("pw-own@default.test", "Before1pass");

    ResponseEntity<String> response = changePassword(alice, "pw-own@default.test", "Before1pass", "After1pass");

    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    assertEquals(HttpStatus.OK, login("pw-own@default.test", "After1pass"));
    assertNotEquals(HttpStatus.OK, login("pw-own@default.test", "Before1pass"));
  }

  @Test
  void customerCannotChangeAnotherCustomersPassword() {
    register("pw-attacker@default.test", "Attack1pass");
    register("pw-victim@default.test", "Victim1pass");
    HttpHeaders attacker = signIn("pw-attacker@default.test", "Attack1pass");

    ResponseEntity<String> response = changePassword(attacker, "pw-victim@default.test", "Victim1pass", "Taken1pass");

    assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    assertEquals(HttpStatus.OK, login("pw-victim@default.test", "Victim1pass"));
  }

  @Test
  void wrongCurrentPasswordIsRefused() {
    register("pw-wrong@default.test", "Right1pass");
    HttpHeaders customer = signIn("pw-wrong@default.test", "Right1pass");

    ResponseEntity<String> response = changePassword(customer, "pw-wrong@default.test", "Wrong1pass", "Other1pass");

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    assertEquals(HttpStatus.OK, login("pw-wrong@default.test", "Right1pass"));
  }

  @Test
  void customerSavesProfile() {
    register("profile@default.test", "Profile1pass");
    HttpHeaders customer = signIn("profile@default.test", "Profile1pass");

    PersistableCustomer update = customer("profile@default.test", null);
    update.getBilling().setFirstName("Renamed");
    update.getBilling().setPhone("9876543210");
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/auth/customer/" + STORE,
        HttpMethod.PATCH, new HttpEntity<>(update, customer), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());

    ResponseEntity<String> profile = testRestTemplate.exchange("/api/v1/auth/customer/profile" + STORE,
        HttpMethod.GET, new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, profile.getStatusCode());
    assertEquals(true, profile.getBody().contains("Renamed"), profile.getBody());
  }

  @Test
  void aGenderChangeIsSaved() {
    register("gender@default.test", "Gender1pass");
    HttpHeaders customer = signIn("gender@default.test", "Gender1pass");

    PersistableCustomer update = customer("gender@default.test", null);
    update.setGender(CustomerGender.M.name());
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/auth/customer/" + STORE,
        HttpMethod.PATCH, new HttpEntity<>(update, customer), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());

    assertEquals(CustomerGender.M, customerService.getByNick("gender@default.test").getGender());
  }

  @Test
  void theProfileUpdateCannotChangeThePassword() {
    register("patch-pw@default.test", "Patch1pass");
    HttpHeaders customer = signIn("patch-pw@default.test", "Patch1pass");

    // Without the current password, a stolen session must not be able to take the account.
    PersistableCustomer update = customer("patch-pw@default.test", "Taken1pass");
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/auth/customer/" + STORE,
        HttpMethod.PATCH, new HttpEntity<>(update, customer), String.class);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
    assertEquals(HttpStatus.OK, login("patch-pw@default.test", "Patch1pass"));
    assertNotEquals(HttpStatus.OK, login("patch-pw@default.test", "Taken1pass"));
  }

  @Test
  void aCustomerCannotRateThemselves() {
    register("self-rated@default.test", "Rated1pass");
    HttpHeaders customer = signIn("self-rated@default.test", "Rated1pass");

    PersistableCustomer update = customer("self-rated@default.test", null);
    update.setRating(5.0);
    update.setRatingCount(500);
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/auth/customer/" + STORE,
        HttpMethod.PATCH, new HttpEntity<>(update, customer), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());

    Customer saved = customerService.getByNick("self-rated@default.test");
    assertNotEquals(500, saved.getCustomerReviewCount() == null ? 0 : saved.getCustomerReviewCount().intValue());
  }

  @Test
  void customerDeletesOwnAccount() {
    register("leaving@default.test", "Leaving1pass");
    HttpHeaders customer = signIn("leaving@default.test", "Leaving1pass");

    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/auth/customer/" + STORE,
        HttpMethod.DELETE, new HttpEntity<>(customer), String.class);

    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    assertNotEquals(HttpStatus.OK, login("leaving@default.test", "Leaving1pass"));
  }

  private ResponseEntity<String> changePassword(HttpHeaders headers, String username, String current, String next) {
    Map<String, String> body = new HashMap<>();
    body.put("username", username);
    body.put("current", current);
    body.put("password", next);
    body.put("repeatPassword", next);
    return testRestTemplate.exchange("/api/v1/auth/customer/password" + STORE, HttpMethod.POST,
        new HttpEntity<>(body, headers), String.class);
  }

  private PersistableCustomer customer(String email, String password) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setPassword(password);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Account");
    billing.setLastName("Holder");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(Constants.DEFAULT_STORE);
    return customer;
  }

  private void register(String email, String password) {
    if (login(email, password) == HttpStatus.OK) {
      return;
    }
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register" + STORE,
        new HttpEntity<>(customer(email, password), getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private HttpStatus login(String email, String password) {
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/login" + STORE,
        new HttpEntity<>(new AuthenticationRequest(email, password)), String.class);
    return HttpStatus.valueOf(response.getStatusCode().value());
  }

  private HttpHeaders signIn(String email, String password) {
    ResponseEntity<AuthenticationResponse> response = testRestTemplate.postForEntity(
        "/api/v1/customer/login" + STORE, new HttpEntity<>(new AuthenticationRequest(email, password)),
        AuthenticationResponse.class);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    HttpHeaders headers = new HttpHeaders();
    headers.set("Authorization", "Bearer " + response.getBody().getToken());
    return headers;
  }
}
