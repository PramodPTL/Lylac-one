package com.salesmanager.test.shop.integration.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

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
 * Audit SEC-05: only the health endpoint is public. Prometheus metrics and the actuator index
 * gave anyone request counts by URI, internal exception class names and connection pool figures.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ActuatorExposureIntegrationTest {

  @Inject
  private TestRestTemplate testRestTemplate;

  @Test
  void prometheusMetricsAreNotPublic() {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/actuator/prometheus", String.class);
    assertNotEquals(HttpStatus.OK, response.getStatusCode(), "metrics were served: " + head(response.getBody()));
  }

  @Test
  void theActuatorIndexIsNotPublic() {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/actuator", String.class);
    assertNotEquals(HttpStatus.OK, response.getStatusCode(), "index was served: " + head(response.getBody()));
  }

  @Test
  void theInfoEndpointIsNotPublic() {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/actuator/info", String.class);
    assertNotEquals(HttpStatus.OK, response.getStatusCode(), "info was served: " + head(response.getBody()));
  }

  @Test
  void healthStaysPublic() {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/actuator/health", String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private static String head(String body) {
    if (body == null) {
      return "";
    }
    return body.length() <= 200 ? body : body.substring(0, 200);
  }
}
