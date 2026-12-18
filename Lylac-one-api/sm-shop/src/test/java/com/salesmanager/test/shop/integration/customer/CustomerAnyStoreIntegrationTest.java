package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.customer.CustomerStoreService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * One account signs in and works at every store; signing in at a store links the account to it
 * (plan module 3.3, ADR 0017).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class CustomerAnyStoreIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Anywhere1pass";

  @Autowired
  private CustomerService customerService;

  @Autowired
  private CustomerStoreService customerStoreService;

  @Autowired
  private MerchantStoreService merchantStoreService;

  @Test
  void oneAccountSignsInAtTwoStores() throws Exception {
    ensureStoreB();
    register("two-stores@any.test", STORE_A);

    ResponseEntity<AuthenticationResponse> atB = login("two-stores@any.test", PASSWORD, STORE_B);

    assertEquals(HttpStatus.OK, atB.getStatusCode());
    Customer customer = customerService.getByNick("two-stores@any.test");
    assertTrue(customerStoreService.isLinked(customer, merchantStoreService.getByCode(STORE_A)));
    assertTrue(customerStoreService.isLinked(customer, merchantStoreService.getByCode(STORE_B)));
  }

  @Test
  void aWrongPasswordAtAnotherStoreIsRefusedAndLinksNothing() throws Exception {
    ensureStoreB();
    register("wrong-at-b@any.test", STORE_A);

    ResponseEntity<AuthenticationResponse> atB = login("wrong-at-b@any.test", "Wrong1pass", STORE_B);

    assertEquals(HttpStatus.UNAUTHORIZED, atB.getStatusCode());
    Customer customer = customerService.getByNick("wrong-at-b@any.test");
    assertFalse(customerStoreService.isLinked(customer, merchantStoreService.getByCode(STORE_B)));
  }

  @Test
  void savingTheProfileAtAnotherStoreKeepsTheHomeStore() {
    ensureStoreB();
    register("home@any.test", STORE_A);
    HttpHeaders atB = bearer(login("home@any.test", PASSWORD, STORE_B).getBody().getToken());

    PersistableCustomer update = customer("home@any.test", null, STORE_B);
    update.getBilling().setFirstName("Moved");
    ResponseEntity<String> saved = testRestTemplate.exchange("/api/v1/auth/customer/?store=" + STORE_B,
        HttpMethod.PATCH, new HttpEntity<>(update, atB), String.class);

    assertEquals(HttpStatus.OK, saved.getStatusCode(), saved.getBody());
    ResponseEntity<String> profileAtA = testRestTemplate.exchange("/api/v1/auth/customer/profile?store=" + STORE_A,
        HttpMethod.GET, new HttpEntity<>(atB), String.class);
    assertTrue(profileAtA.getBody().contains("Moved"), profileAtA.getBody());
    assertEquals(STORE_A, customerService.getByNick("home@any.test").getMerchantStore().getCode());
  }

  @Test
  void theDeliveryAddressCanBeSavedAtAStoreNotOrderedFromYet() throws Exception {
    ensureStoreB();
    register("address@any.test", STORE_A);
    HttpHeaders atA = bearer(login("address@any.test", PASSWORD, STORE_A).getBody().getToken());

    // Checkout at store B saves the address first (plan module 5.3). The delivery address
    // leaves out the city, postal code and country, which come from the billing address.
    String body = "{\"billing\":{\"firstName\":\"Asha\",\"lastName\":\"Rao\",\"address\":\"12 MG Road\","
        + "\"city\":\"Pune\",\"postalCode\":\"411001\",\"country\":\"IN\",\"stateProvince\":\"MH\","
        + "\"phone\":\"9000000002\"},"
        + "\"delivery\":{\"firstName\":\"Asha\",\"lastName\":\"Rao\",\"address\":\"Flat 4, 12 MG Road\","
        + "\"stateProvince\":\"MH\"}}";
    HttpHeaders json = new HttpHeaders(atA);
    json.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
    ResponseEntity<String> saved = testRestTemplate.exchange("/api/v1/auth/customer/address?store=" + STORE_B,
        HttpMethod.PATCH, new HttpEntity<>(body, json), String.class);
    assertEquals(HttpStatus.OK, saved.getStatusCode(), saved.getBody());

    ResponseEntity<String> profile = testRestTemplate.exchange("/api/v1/auth/customer/profile?store=" + STORE_A,
        HttpMethod.GET, new HttpEntity<>(atA), String.class);
    tools.jackson.databind.JsonNode read = new tools.jackson.databind.ObjectMapper().readTree(profile.getBody());
    assertEquals("Flat 4, 12 MG Road", read.get("delivery").get("address").asString(), profile.getBody());
    assertEquals("Pune", read.get("delivery").get("city").asString(), profile.getBody());
    // The state stays the state; it overwrote the delivery postal code.
    assertEquals("411001", read.get("delivery").get("postalCode").asString(), profile.getBody());
    assertEquals("MH", read.get("delivery").get("stateProvince").asString(), profile.getBody());
    assertEquals("12 MG Road", read.get("billing").get("address").asString(), profile.getBody());
  }

  @Test
  void theDeliveryAddressAloneCanBeChanged() throws Exception {
    register("onlydelivery@any.test", STORE_A);
    HttpHeaders atA = bearer(login("onlydelivery@any.test", PASSWORD, STORE_A).getBody().getToken());

    // The storefront's Saved address screen sends the delivery address only (plan module 10e).
    String body = "{\"delivery\":{\"firstName\":\"Asha\",\"lastName\":\"Rao\",\"phone\":\"9000000003\","
        + "\"address\":\"7 Lake View\",\"city\":\"Mysuru\",\"stateProvince\":\"KA\","
        + "\"postalCode\":\"570001\",\"country\":\"IN\"}}";
    HttpHeaders json = new HttpHeaders(atA);
    json.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
    ResponseEntity<String> saved = testRestTemplate.exchange("/api/v1/auth/customer/address?store=" + STORE_A,
        HttpMethod.PATCH, new HttpEntity<>(body, json), String.class);
    assertEquals(HttpStatus.OK, saved.getStatusCode(), saved.getBody());

    ResponseEntity<String> profile = testRestTemplate.exchange("/api/v1/auth/customer/profile?store=" + STORE_A,
        HttpMethod.GET, new HttpEntity<>(atA), String.class);
    tools.jackson.databind.JsonNode read = new tools.jackson.databind.ObjectMapper().readTree(profile.getBody());
    assertEquals("7 Lake View", read.get("delivery").get("address").asString(), profile.getBody());
    assertEquals("Mysuru", read.get("delivery").get("city").asString(), profile.getBody());
    assertEquals("570001", read.get("delivery").get("postalCode").asString(), profile.getBody());
    assertEquals("9000000003", read.get("delivery").get("phone").asString(), profile.getBody());
    // The billing address keeps the name the account was registered with.
    assertEquals("Any", read.get("billing").get("firstName").asString(), profile.getBody());
  }

  private void register(String email, String store) {
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + store,
        new HttpEntity<>(customer(email, PASSWORD, store)), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private ResponseEntity<AuthenticationResponse> login(String email, String password, String store) {
    return testRestTemplate.postForEntity("/api/v1/customer/login?store=" + store,
        new HttpEntity<>(new AuthenticationRequest(email, password)), AuthenticationResponse.class);
  }

  private static HttpHeaders bearer(String token) {
    HttpHeaders headers = new HttpHeaders();
    headers.set("Authorization", "Bearer " + token);
    return headers;
  }

  private static PersistableCustomer customer(String email, String password, String store) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(password);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Any");
    billing.setLastName("Store");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(store);
    return customer;
  }
}
