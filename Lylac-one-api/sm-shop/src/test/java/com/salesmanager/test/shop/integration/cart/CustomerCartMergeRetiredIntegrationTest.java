package com.salesmanager.test.shop.integration.cart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.shoppingcart.ShoppingCartService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.ObjectMapper;

/**
 * Release 0 closes the unsafe cart merge path (customer frontend Phase 2 plan, section B.2): the
 * two GET routes that claimed and merged carts are gone, and a customer's "current cart" is
 * chosen from the request store's open carts only.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CustomerCartMergeRetiredIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Merge1pass";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired private DataSource dataSource;
  @Autowired private CustomerService customerService;
  @Autowired private MerchantStoreService merchantStoreService;
  @Autowired private ShoppingCartService shoppingCartService;

  @Test
  void theMergeRoutesAreGoneAndClaimNothing() throws Exception {
    Account buyer = newBuyer();
    String code = guestCart("mergeretired");

    ResponseEntity<String> merge = testRestTemplate.exchange(
        "/api/v1/auth/customer/cart?cart=" + code + "&store=" + STORE_A, HttpMethod.GET,
        new HttpEntity<>(buyer.headers()), String.class);
    assertEquals(HttpStatus.NOT_FOUND, merge.getStatusCode(), merge.getBody());

    ResponseEntity<String> byId = testRestTemplate.exchange(
        "/api/v1/auth/customer/" + buyer.customer().getId() + "/cart?cart=" + code + "&store=" + STORE_A,
        HttpMethod.GET, new HttpEntity<>(buyer.headers()), String.class);
    assertEquals(HttpStatus.NOT_FOUND, byId.getStatusCode(), byId.getBody());

    assertNull(ownerOf(code), "the guest cart must stay unowned");
  }

  @Test
  void theCurrentCartIsChosenFromTheRequestStoreOnly() throws Exception {
    ensureStoreB();
    Account buyer = newBuyer();
    String code = guestCart("mergestore");
    new JdbcTemplate(dataSource).update(
        "UPDATE SALESMANAGER.SHOPPING_CART SET CUSTOMER_ID = ? WHERE SHP_CART_CODE = ?",
        buyer.customer().getId(), code);
    Customer customer = customerService.getById(buyer.customer().getId());

    // Store B must not see, reprice, save or delete the customer's store A cart.
    assertNull(shoppingCartService.getShoppingCart(customer, merchantStoreService.getByCode(STORE_B)));
    ShoppingCart storeACart = shoppingCartService.getShoppingCart(customer, merchantStoreService.getByCode(STORE_A));
    assertNotNull(storeACart);
    assertEquals(code, storeACart.getShoppingCartCode());
    assertEquals(1, storeACart.getLineItems().size());
  }

  private Long ownerOf(String code) {
    return new JdbcTemplate(dataSource).queryForObject(
        "SELECT CUSTOMER_ID FROM SALESMANAGER.SHOPPING_CART WHERE SHP_CART_CODE = ?", Long.class, code);
  }

  private String guestCart(String productCode) throws Exception {
    ReadableProduct product = sampleProduct(productCode);
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/cart?store=" + STORE_A, HttpMethod.POST,
        new HttpEntity<>("{\"product\":\"" + product.getSku() + "\",\"quantity\":1}", headers), String.class);
    assertTrue(response.getStatusCode().is2xxSuccessful(), response.getBody());
    return JSON.readTree(response.getBody()).get("code").asText();
  }

  private record Account(Customer customer, HttpHeaders headers) {
  }

  private Account newBuyer() {
    String email = "mg-" + UUID.randomUUID().toString().substring(0, 8) + "@cart.test";
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(PASSWORD);
    customer.setGender(CustomerGender.M.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Merge");
    billing.setLastName("Buyer");
    billing.setAddress("1 Main road");
    billing.setCity("Pune");
    billing.setPostalCode("411001");
    billing.setCountry("CA");
    billing.setZone("QC");
    billing.setPhone("9000000001");
    customer.setBilling(billing);
    customer.setStoreCode(STORE_A);
    ResponseEntity<String> registered = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
        new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, registered.getStatusCode(), registered.getBody());
    ResponseEntity<AuthenticationResponse> login = testRestTemplate.postForEntity(
        "/api/v1/customer/login?store=" + STORE_A, new HttpEntity<>(new AuthenticationRequest(email, PASSWORD)),
        AuthenticationResponse.class);
    assertEquals(HttpStatus.OK, login.getStatusCode());
    HttpHeaders headers = new HttpHeaders();
    headers.set("Authorization", "Bearer " + login.getBody().getToken());
    return new Account(customerService.getByNick(email), headers);
  }
}
