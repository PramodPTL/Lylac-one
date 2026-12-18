package com.salesmanager.test.shop.integration.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Sample tenant-isolation test (plan module 0.5). Store B's admin may read store B's
 * branding. The matching refusal on the DEFAULT store is added with the fix in module 1.6:
 * written here first, it showed that the store check lets any store admin into every store.
 * Later phases copy this shape for every endpoint that takes a store code.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CrossStoreAccessIntegrationTest extends ServicesTestSupport {

  @Test
  void storeAdminReadsOwnStoreBranding() {
    ResponseEntity<String> response = testRestTemplate.exchange(
        "/api/v1/private/store/" + STORE_B + "/marketing", HttpMethod.GET,
        new HttpEntity<>(storeBAdminHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }
}
