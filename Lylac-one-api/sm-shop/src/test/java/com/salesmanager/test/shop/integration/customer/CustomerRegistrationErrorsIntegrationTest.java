package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Registration answers each mistake with a status the storefront can explain (plan module 2.3):
 * 409 for an email that is already registered, 400 for a missing country. The backend has no
 * customer password policy; the storefront checks passwords before sending them.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class CustomerRegistrationErrorsIntegrationTest extends ServicesTestSupport {

  private static final String REGISTER = "/api/v1/customer/register?store=" + Constants.DEFAULT_STORE;

  @Test
  void registeringTheSameEmailTwiceIsAConflict() {
    PersistableCustomer customer = customer("twice@default.test", "Twice1pass", "IN");
    ResponseEntity<String> first = testRestTemplate.postForEntity(REGISTER, new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, first.getStatusCode(), first.getBody());

    ResponseEntity<String> second = testRestTemplate.postForEntity(REGISTER,
        new HttpEntity<>(customer("twice@default.test", "Twice1pass", "IN")), String.class);
    assertEquals(HttpStatus.CONFLICT, second.getStatusCode(), second.getBody());
    assertTrue(second.getBody().contains("already registered"), second.getBody());
  }

  @Test
  void registeringWithoutACountryIsABadRequest() {
    ResponseEntity<String> response = testRestTemplate.postForEntity(REGISTER,
        new HttpEntity<>(customer("nocountry@default.test", "Country1pass", null)), String.class);
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
  }

  private static PersistableCustomer customer(String email, String password, String country) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setPassword(password);
    customer.setLanguage("en");
    customer.setStoreCode(Constants.DEFAULT_STORE);
    Address billing = new Address();
    billing.setFirstName("New");
    billing.setLastName("Shopper");
    billing.setCountry(country);
    billing.setPhone("9876543210");
    customer.setBilling(billing);
    return customer;
  }
}
