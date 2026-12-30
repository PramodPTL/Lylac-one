package com.salesmanager.test.shop.integration.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;

/**
 * Rebranding phase 1: the OpenAPI spec is titled Lylac-One, and stays at /v3/api-docs/shopizer
 * (the group name is an approval item, A7 in docs/rebranding/rebranding-plan.md).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ApiDocumentationIntegrationTest {

  @Inject
  private TestRestTemplate testRestTemplate;

  @Test
  void theSpecIsTitledLylacOneAtItsExistingAddress() {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/v3/api-docs/shopizer", String.class);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertTrue(response.getBody().contains("\"title\":\"Lylac-One API\""),
        "spec info: " + response.getBody().substring(0, Math.min(300, response.getBody().length())));
  }
}
