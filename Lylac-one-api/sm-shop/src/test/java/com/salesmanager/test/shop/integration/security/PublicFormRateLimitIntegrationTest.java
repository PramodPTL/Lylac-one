package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.RequestRateLimiter;
import com.salesmanager.shop.store.security.RequestRateLimiter.Limit;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.ObjectMapper;

/**
 * Audit GAP-10: password reset requests, customer registration and the contact forms are limited
 * per address (contact: per address and store). The test lowers each limit for its own run; the
 * test JVM otherwise sets them high (sm-shop/pom.xml) so other tests are not counted against them.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class PublicFormRateLimitIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired
  private RequestRateLimiter limiter;

  // The app's legacy PropertyPlaceholderConfigurer can't resolve ${local.server.port}, so ask the context.
  @Autowired
  private WebServerApplicationContext context;

  private final HttpClient client = HttpClient.newHttpClient();

  @BeforeEach
  void lowLimits() {
    limiter.clear();
    for (Limit limit : Limit.values()) {
      limiter.setLimit(limit, 2, Duration.ofMinutes(15));
    }
  }

  @AfterEach
  void configuredLimits() {
    limiter.restoreConfiguredLimits();
    limiter.clear();
  }

  @Test
  void passwordResetRequestsAreLimited() {
    Map<String, String> body = new HashMap<>();
    body.put("username", "gap10-nobody@default.test");
    body.put("returnUrl", "/");
    String path = "/api/v1/customer/password/reset/request?store=" + Constants.DEFAULT_STORE;

    assertEquals(200, status(post(path, body)));
    assertEquals(200, status(post(path, body)));
    HttpResponse<String> third = post(path, body);
    assertRefused(third);

    // the admin form shares the password reset count from the same address
    Map<String, String> admin = new HashMap<>();
    admin.put("username", "gap10-nobody-admin@default.test");
    admin.put("returnUrl", "http://localhost:4200");
    assertRefused(post("/api/v1/user/password/reset/request?store=" + Constants.DEFAULT_STORE, admin));
  }

  @Test
  void customerRegistrationIsLimited() {
    String path = "/api/v1/customer/register?store=" + Constants.DEFAULT_STORE;
    assertEquals(200, status(post(path, customer("gap10-first@default.test"))));
    assertEquals(200, status(post(path, customer("gap10-second@default.test"))));
    assertRefused(post(path, customer("gap10-third@default.test")));
  }

  @Test
  void contactFormsAreLimitedPerStore() {
    ensureStoreB();
    Map<String, String> form = new HashMap<>();
    form.put("name", "Gap Ten");
    form.put("subject", "Opening hours");
    form.put("email", "gap10-contact@default.test");
    form.put("comment", "When do you open?");
    String storeA = "/api/v1/contact?store=" + STORE_A;

    assertNotEquals(429, status(post(storeA, form)));
    assertNotEquals(429, status(post(storeA, form)));
    assertRefused(post(storeA, form));

    // another pharmacy's inbox is counted apart
    assertNotEquals(429, status(post("/api/v1/contact?store=" + STORE_B, form)));
  }

  private static void assertRefused(HttpResponse<String> response) {
    assertEquals(HttpStatus.TOO_MANY_REQUESTS.value(), response.statusCode(), response.body());
    String retryAfter = response.headers().firstValue(HttpHeaders.RETRY_AFTER).orElse(null);
    assertNotNull(retryAfter);
    assertEquals(true, Long.parseLong(retryAfter) > 0, retryAfter);
  }

  private static int status(HttpResponse<String> response) {
    return response.statusCode();
  }

  /**
   * Plain JDK client: the test RestTemplate's HTTP client waits out a 429's Retry-After (15
   * minutes here) and asks again, as a browser does not.
   */
  private HttpResponse<String> post(String path, Object body) {
    try {
      HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + context.getWebServer().getPort() + path))
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)))
          .build();
      return client.send(request, HttpResponse.BodyHandlers.ofString());
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private static PersistableCustomer customer(String email) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setPassword("Limit1pass");
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Rate");
    billing.setLastName("Limit");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(Constants.DEFAULT_STORE);
    return customer;
  }
}
