package com.salesmanager.test.shop.integration.qa;

import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Small helpers shared by the QA regression tests (static, so the test classes keep the usual parent). */
final class QaHttp {

  static final ObjectMapper JSON = new ObjectMapper();

  private QaHttp() {
  }

  static ResponseEntity<String> send(TestRestTemplate rest, HttpMethod method, String url, String body,
      HttpHeaders auth) {
    HttpHeaders headers = new HttpHeaders();
    if (auth != null) {
      headers.addAll(auth);
    }
    headers.setContentType(MediaType.APPLICATION_JSON);
    return rest.exchange(url, method, new HttpEntity<>(body, headers), String.class);
  }

  /**
   * Sends one request with no automatic retry. The test client's HttpClient retries a 429 after
   * its Retry-After, which would make a sign-in lock look like a hang.
   */
  static ResponseEntity<String> sendOnce(TestRestTemplate rest, HttpMethod method, String url, String body) {
    try {
      java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder(
              java.net.URI.create(rest.getRootUri() + url))
          .header("Content-Type", "application/json")
          .method(method.name(), java.net.http.HttpRequest.BodyPublishers.ofString(body))
          .build();
      java.net.http.HttpResponse<String> response = java.net.http.HttpClient.newHttpClient()
          .send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
      HttpHeaders headers = new HttpHeaders();
      response.headers().map().forEach(headers::addAll);
      return ResponseEntity.status(response.statusCode()).headers(headers).body(response.body());
    } catch (java.io.IOException e) {
      throw new java.io.UncheckedIOException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  static HttpHeaders bearer(String token) {
    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(token);
    return headers;
  }

  static JsonNode json(ResponseEntity<String> response) {
    return JSON.readTree(response.getBody());
  }

  static String address(String first) {
    return "{\"firstName\":\"" + first + "\",\"lastName\":\"Qa\",\"address\":\"1 Main road\",\"city\":\"Pune\","
        + "\"postalCode\":\"411001\",\"country\":\"CA\",\"stateProvince\":\"QC\",\"phone\":\"9000000001\"}";
  }

  static String registration(String email, String password, String repeat) {
    return "{\"emailAddress\":\"" + email + "\",\"password\":\"" + password + "\",\"repeatPassword\":\"" + repeat
        + "\",\"firstName\":\"Qa\",\"lastName\":\"Buyer\",\"language\":\"en\",\"billing\":" + address("Qa")
        + ",\"delivery\":" + address("Qa") + "}";
  }
}
