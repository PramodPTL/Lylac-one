package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * A store admin sees the customers who used their store, and only a platform administrator
 * changes or deletes an account (plan module 3.4, ADR 0017).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class CustomerStoreAdminViewIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "AdminView1pass";

  @Autowired
  private CustomerService customerService;

  @Test
  void aStoreAdminSeesACustomerOnlyOnceTheyUseTheStore() throws Exception {
    HttpHeaders storeBAdmin = storeBAdminHeader();
    register("visitor@view.test", STORE_A);
    Long id = customerService.getByNick("visitor@view.test").getId();

    assertFalse(list(storeBAdmin).contains("visitor@view.test"));
    assertEquals(HttpStatus.NOT_FOUND, read(id, storeBAdmin).getStatusCode());

    ResponseEntity<String> signIn = testRestTemplate.postForEntity("/api/v1/customer/login?store=" + STORE_B,
        new HttpEntity<>(new AuthenticationRequest("visitor@view.test", PASSWORD)), String.class);
    assertEquals(HttpStatus.OK, signIn.getStatusCode());

    assertTrue(list(storeBAdmin).contains("visitor@view.test"));
    assertEquals(HttpStatus.OK, read(id, storeBAdmin).getStatusCode());
  }

  @Test
  void aStoreAdminCannotChangeOrDeleteAnAccount() throws Exception {
    HttpHeaders storeBAdmin = storeBAdminHeader();
    register("kept@view.test", STORE_B);
    Long id = customerService.getByNick("kept@view.test").getId();

    PersistableCustomer change = customer("kept@view.test", null, STORE_B);
    ResponseEntity<String> update = testRestTemplate.exchange("/api/v1/private/customer/" + id + "?store=" + STORE_B,
        HttpMethod.PUT, new HttpEntity<>(change, storeBAdmin), String.class);
    ResponseEntity<String> delete = testRestTemplate.exchange("/api/v1/private/customer/" + id + "?store=" + STORE_B,
        HttpMethod.DELETE, new HttpEntity<>(storeBAdmin), String.class);

    assertEquals(HttpStatus.FORBIDDEN, update.getStatusCode(), update.getBody());
    assertEquals(HttpStatus.FORBIDDEN, delete.getStatusCode(), delete.getBody());
    assertEquals(id, customerService.getByNick("kept@view.test").getId());
  }

  @Test
  void aPlatformAdminCanDeleteAnAccount() throws Exception {
    register("gone@view.test", STORE_A);
    Long id = customerService.getByNick("gone@view.test").getId();

    ResponseEntity<String> delete = testRestTemplate.exchange("/api/v1/private/customer/" + id + "?store=" + STORE_A,
        HttpMethod.DELETE, new HttpEntity<>(getHeader()), String.class);

    assertEquals(HttpStatus.OK, delete.getStatusCode(), delete.getBody());
    assertNull(customerService.getByNick("gone@view.test"));
  }

  private String list(HttpHeaders admin) {
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/customers?count=500&store=" + STORE_B,
        HttpMethod.GET, new HttpEntity<>(admin), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return response.getBody();
  }

  private ResponseEntity<String> read(Long id, HttpHeaders admin) {
    return testRestTemplate.exchange("/api/v1/private/customer/" + id + "?store=" + STORE_B, HttpMethod.GET,
        new HttpEntity<>(admin), String.class);
  }

  private void register(String email, String store) {
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + store,
        new HttpEntity<>(customer(email, PASSWORD, store)), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private static PersistableCustomer customer(String email, String password, String store) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(password);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Admin");
    billing.setLastName("View");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(store);
    return customer;
  }
}
