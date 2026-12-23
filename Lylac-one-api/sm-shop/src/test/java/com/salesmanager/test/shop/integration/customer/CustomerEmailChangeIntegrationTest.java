package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Audit SEC-04: a customer, or a platform admin editing a customer, cannot give an account an
 * email address that another account already uses. Order mail and pharmacy contact for one
 * person would otherwise go to someone else.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CustomerEmailChangeIntegrationTest extends ServicesTestSupport {

  private static final String STORE = "?store=" + Constants.DEFAULT_STORE;

  @Autowired
  private CustomerService customerService;

  @Test
  void aCustomerCannotTakeAnotherAccountsEmail() {
    register("sec04-taker@default.test", "Taker1pass");
    register("sec04-owner@default.test", "Owner1pass");
    HttpHeaders taker = signIn("sec04-taker@default.test", "Taker1pass");

    ResponseEntity<String> response = patchOwnProfile(taker, customer("sec04-owner@default.test"));

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode(), response.getBody());
    assertEquals("sec04-taker@default.test", emailOf("sec04-taker@default.test"));
  }

  @Test
  void theCheckIgnoresLetterCase() {
    register("sec04-case-taker@default.test", "Taker1pass");
    register("sec04-case-owner@default.test", "Owner1pass");
    HttpHeaders taker = signIn("sec04-case-taker@default.test", "Taker1pass");

    ResponseEntity<String> response = patchOwnProfile(taker, customer("SEC04-Case-Owner@Default.test"));

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode(), response.getBody());
    assertEquals("sec04-case-taker@default.test", emailOf("sec04-case-taker@default.test"));
  }

  @Test
  void aFreeAddressIsSaved() {
    register("sec04-mover@default.test", "Mover1pass");
    HttpHeaders mover = signIn("sec04-mover@default.test", "Mover1pass");

    ResponseEntity<String> response = patchOwnProfile(mover, customer("sec04-moved@default.test"));

    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    assertEquals("sec04-moved@default.test", emailOf("sec04-mover@default.test"));
  }

  @Test
  void keepingTheSameAddressIsAllowed() {
    register("sec04-keeper@default.test", "Keeper1pass");
    HttpHeaders keeper = signIn("sec04-keeper@default.test", "Keeper1pass");

    ResponseEntity<String> response = patchOwnProfile(keeper, customer("Sec04-Keeper@default.test"));

    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  @Test
  void aPlatformAdminCannotGiveACustomerAnotherAccountsEmail() {
    register("sec04-admin-edit@default.test", "Edited1pass");
    register("sec04-admin-owner@default.test", "Owner1pass");
    Long id = customerService.getByNick("sec04-admin-edit@default.test").getId();

    PersistableCustomer update = customer("sec04-admin-owner@default.test");
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/customer/" + id + STORE,
        HttpMethod.PUT, new HttpEntity<>(update, getHeader()), String.class);

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode(), response.getBody());
    assertEquals("sec04-admin-edit@default.test", emailOf("sec04-admin-edit@default.test"));
  }

  private String emailOf(String nick) {
    return customerService.getByNick(nick).getEmailAddress();
  }

  private ResponseEntity<String> patchOwnProfile(HttpHeaders headers, PersistableCustomer update) {
    return testRestTemplate.exchange("/api/v1/auth/customer/" + STORE, HttpMethod.PATCH,
        new HttpEntity<>(update, headers), String.class);
  }

  private PersistableCustomer customer(String email) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Email");
    billing.setLastName("Changer");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(Constants.DEFAULT_STORE);
    return customer;
  }

  private void register(String email, String password) {
    if (login(email, password) == HttpStatus.OK) {
      return;
    }
    PersistableCustomer customer = customer(email);
    customer.setPassword(password);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register" + STORE,
        new HttpEntity<>(customer, getHeader()), String.class);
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
