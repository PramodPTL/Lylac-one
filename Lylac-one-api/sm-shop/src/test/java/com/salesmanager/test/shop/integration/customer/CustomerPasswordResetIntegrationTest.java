package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * The reset-by-email flow the storefront's reset page uses (plan module 2.5).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class CustomerPasswordResetIntegrationTest extends ServicesTestSupport {

  private static final String STORE = Constants.DEFAULT_STORE;
  private static final String EMAIL = "forgetful@default.test";

  @Autowired
  private CustomerService customerService;

  @Autowired
  private MerchantStoreService merchantStoreService;

  @Test
  void unknownEmailGetsTheSameAnswerAsAKnownOne() {
    ResponseEntity<String> response = requestReset("nobody-here@default.test");
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  @Test
  void resetLinkSetsANewPasswordOnce() throws Exception {
    register(EMAIL, "Forgot1pass");
    ResponseEntity<String> request = requestReset(EMAIL);
    // The test server sends no mail; the token is read back from the database instead.
    String token = resetToken();
    assertNotNull(token, "reset request did not store a token: " + request.getBody());

    assertEquals(HttpStatus.OK, testRestTemplate.getForEntity(
        "/api/v1/customer/" + STORE + "/reset/" + token, String.class).getStatusCode());

    ResponseEntity<String> set = setPassword(token, "Remember1x");
    assertEquals(HttpStatus.OK, set.getStatusCode(), set.getBody());
    assertEquals(HttpStatus.OK, login(EMAIL, "Remember1x"));
    assertNotEquals(HttpStatus.OK, login(EMAIL, "Forgot1pass"));

    ResponseEntity<String> again = setPassword(token, "Another1x");
    assertTrue(again.getStatusCode().is4xxClientError(), "second use: " + again.getStatusCode());
    assertEquals(HttpStatus.OK, login(EMAIL, "Remember1x"));
  }

  @Test
  void unknownTokenIsRefused() {
    ResponseEntity<String> verify = testRestTemplate.getForEntity(
        "/api/v1/customer/" + STORE + "/reset/not-a-token", String.class);
    assertTrue(verify.getStatusCode().is4xxClientError(), "verify: " + verify.getStatusCode());
    assertTrue(setPassword("not-a-token", "Whatever1x").getStatusCode().is4xxClientError());
  }

  private String resetToken() throws Exception {
    Customer customer = customerService.getByNick(EMAIL, merchantStoreService.getByCode(STORE).getId());
    return customer.getCredentialsResetRequest() == null ? null
        : customer.getCredentialsResetRequest().getCredentialsRequest();
  }

  private ResponseEntity<String> requestReset(String email) {
    return testRestTemplate.postForEntity("/api/v1/customer/password/reset/request?store=" + STORE,
        new HttpEntity<>(Map.of("username", email, "returnUrl", "/")), String.class);
  }

  private ResponseEntity<String> setPassword(String token, String password) {
    return testRestTemplate.postForEntity("/api/v1/customer/" + STORE + "/password/" + token,
        new HttpEntity<>(Map.of("password", password, "repeatPassword", password)), String.class);
  }

  private void register(String email, String password) {
    if (login(email, password) == HttpStatus.OK) {
      return;
    }
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setPassword(password);
    customer.setLanguage("en");
    customer.setStoreCode(STORE);
    Address billing = new Address();
    billing.setFirstName("Forgetful");
    billing.setLastName("Shopper");
    billing.setCountry("IN");
    customer.setBilling(billing);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE,
        new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private HttpStatus login(String email, String password) {
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/login?store=" + STORE,
        new HttpEntity<>(new AuthenticationRequest(email, password)), String.class);
    return HttpStatus.valueOf(response.getStatusCode().value());
  }
}
