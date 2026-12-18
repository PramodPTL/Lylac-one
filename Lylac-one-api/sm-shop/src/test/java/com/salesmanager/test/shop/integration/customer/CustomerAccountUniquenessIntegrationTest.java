package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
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
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * One customer account per sign-in name across the platform, and a link to the store where it
 * was created (plan module 3.2, ADR 0017).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class CustomerAccountUniquenessIntegrationTest extends ServicesTestSupport {

  @Autowired
  private CustomerService customerService;

  @Autowired
  private CustomerStoreService customerStoreService;

  @Autowired
  private MerchantStoreService merchantStoreService;

  @Test
  void registrationLinksTheAccountToItsStore() throws Exception {
    ensureStoreB();
    assertEquals(HttpStatus.OK, register("linked@unique.test", STORE_B).getStatusCode());

    Customer customer = customerService.getByNick("linked@unique.test");
    assertNotNull(customer);
    assertEquals(STORE_B, customer.getMerchantStore().getCode());
    assertTrue(customerStoreService.isLinked(customer, merchantStoreService.getByCode(STORE_B)));
    assertFalse(customerStoreService.isLinked(customer, merchantStoreService.getByCode(STORE_A)));
  }

  @Test
  void theSameEmailCannotOpenASecondAccountAtAnotherStore() {
    ensureStoreB();
    assertEquals(HttpStatus.OK, register("once@unique.test", STORE_A).getStatusCode());

    ResponseEntity<String> second = register("once@unique.test", STORE_B);

    assertEquals(HttpStatus.CONFLICT, second.getStatusCode(), second.getBody());
    assertEquals(STORE_A, customerService.getByNick("once@unique.test").getMerchantStore().getCode());
  }

  @Test
  void anAdminCannotCreateASecondAccountForTheSameEmail() {
    ensureStoreB();
    assertEquals(HttpStatus.OK, register("walkin@unique.test", STORE_A).getStatusCode());

    ResponseEntity<String> created = testRestTemplate.postForEntity("/api/v1/private/customer?store=" + STORE_B,
        new HttpEntity<>(customer("walkin@unique.test", null, STORE_B), getHeader()), String.class);

    assertEquals(HttpStatus.CONFLICT, created.getStatusCode(), created.getBody());
  }

  private ResponseEntity<String> register(String email, String store) {
    return testRestTemplate.postForEntity("/api/v1/customer/register?store=" + store,
        new HttpEntity<>(customer(email, "Unique1pass", store)), String.class);
  }

  private static PersistableCustomer customer(String email, String password, String store) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setPassword(password);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Unique");
    billing.setLastName("Shopper");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(store);
    return customer;
  }
}
