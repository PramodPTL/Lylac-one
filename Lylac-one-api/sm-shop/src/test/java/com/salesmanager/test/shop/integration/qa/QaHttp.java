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
