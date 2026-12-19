package com.salesmanager.test.shop.integration.cart;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.shoppingcart.PersistableShoppingCartItem;
import com.salesmanager.shop.model.shoppingcart.ReadableShoppingCart;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/** A cart line can never hold a negative or zero quantity (system audit BE-1). */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CartQuantityIntegrationTest extends ServicesTestSupport {

  @Test
  void negativeAndZeroQuantitiesNeverReachTheCart() {
    String sku = sampleProduct("qty-one").getSku();
    String other = sampleProduct("qty-two").getSku();

    assertStatus(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, "/api/v1/cart", item(sku, -2)));
    assertStatus(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, "/api/v1/cart", item(sku, 0)));

    String cart = testRestTemplate.postForEntity("/api/v1/cart", item(sku, 2), ReadableShoppingCart.class)
        .getBody().getCode();

    assertStatus(HttpStatus.BAD_REQUEST, send(HttpMethod.PUT, "/api/v1/cart/" + cart, item(sku, -1)));
    assertStatus(HttpStatus.BAD_REQUEST, send(HttpMethod.PUT, "/api/v1/cart/" + cart, item(other, -1)));
    assertStatus(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, "/api/v1/cart/" + cart + "/multi",
        new PersistableShoppingCartItem[] { item(other, -3) }));
    // zero for something that is not in the cart adds nothing
    send(HttpMethod.PUT, "/api/v1/cart/" + cart, item(other, 0));
    send(HttpMethod.POST, "/api/v1/cart/" + cart + "/multi", new PersistableShoppingCartItem[] { item(other, 0) });

    ReadableShoppingCart result = testRestTemplate
        .getForEntity("/api/v1/cart/" + cart, ReadableShoppingCart.class).getBody();
    assertEquals(1, result.getProducts().size());
    assertEquals(2, result.getQuantity());
  }

  private static PersistableShoppingCartItem item(String sku, int quantity) {
    PersistableShoppingCartItem item = new PersistableShoppingCartItem();
    item.setProduct(sku);
    item.setQuantity(quantity);
    return item;
  }

  private ResponseEntity<String> send(HttpMethod method, String path, Object body) {
    return testRestTemplate.exchange(path, method, new HttpEntity<>(body), String.class);
  }

  private static void assertStatus(HttpStatus expected, ResponseEntity<String> response) {
    assertEquals(expected, response.getStatusCode(), response.getBody());
  }
}
