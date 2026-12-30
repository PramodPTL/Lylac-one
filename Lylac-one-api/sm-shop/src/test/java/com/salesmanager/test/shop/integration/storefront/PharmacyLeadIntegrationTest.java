package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Demo requests (brand site plan, module 3.1): anyone sends one and learns only that it was
 * received; bad input is refused by field; a program that fills the hidden field is not saved; only
 * the platform admin reads and changes them, never a store's admin.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class PharmacyLeadIntegrationTest extends StorefrontTestSupport {

  private static final String PLATFORM = "/api/v1/private/platform/leads";

  private static String unique() {
    return "Lead Pharmacy " + UUID.randomUUID().toString().substring(0, 8);
  }

  private ResponseEntity<String> ask(String name, String pharmacy, String city, String phone, String extra) {
    return send(HttpMethod.POST, "/api/v1/leads", "{\"name\":\"" + name + "\",\"pharmacyName\":\"" + pharmacy
        + "\",\"city\":\"" + city + "\",\"phone\":\"" + phone + "\"" + extra + "}", null);
  }

  private JsonNode find(String pharmacy, String query) {
    ResponseEntity<String> list = send(HttpMethod.GET, PLATFORM + "?count=200" + query, null, getHeader());
    assertEquals(HttpStatus.OK, list.getStatusCode(), list.getBody());
    for (JsonNode lead : json(list.getBody()).path("leads")) {
      if (pharmacy.equals(lead.path("pharmacyName").asText())) {
        return lead;
      }
    }
    return null;
  }

  @Test
  void aRequestReachesThePlatformAdminWhoWorksOnIt() {
    String pharmacy = unique();
    ResponseEntity<String> sent = ask(" Asha ", pharmacy, "Jodhpur", "+91 98765 43210", ",\"bestTime\":\"evening\"");
    assertEquals(HttpStatus.CREATED, sent.getStatusCode(), sent.getBody());
    assertEquals("{\"received\":true}", sent.getBody());

    JsonNode lead = find(pharmacy, "&status=NEW");
    assertEquals("Asha", lead.path("name").asText());
    assertEquals("9876543210", lead.path("phone").asText());
    assertEquals("EVENING", lead.path("bestTime").asText());

    String one = PLATFORM + "/" + lead.path("id").asLong();
    ResponseEntity<String> changed = send(HttpMethod.PATCH, one, "{\"status\":\"CONTACTED\",\"note\":\"Call again\"}", getHeader());
    assertEquals(HttpStatus.OK, changed.getStatusCode(), changed.getBody());
    // a field that is not sent stays as it is
    JsonNode noteKept = json(send(HttpMethod.PATCH, one, "{\"status\":\"DEMO_DONE\"}", getHeader()).getBody());
    assertEquals("Call again", noteKept.path("note").asText());
    assertEquals("DEMO_DONE", noteKept.path("status").asText());
    assertTrue(find(pharmacy, "&status=NEW") == null, "it is no longer new");
  }

  @Test
  void badInputIsRefusedByField() {
    String pharmacy = unique();
    assertRefused("LEAD_NAME", ask(" ", pharmacy, "Jodhpur", "9876543210", ""));
    assertRefused("LEAD_PHARMACY", ask("Asha", "", "Jodhpur", "9876543210", ""));
    assertRefused("LEAD_CITY", ask("Asha", pharmacy, "x".repeat(81), "9876543210", ""));
    assertRefused("LEAD_PHONE", ask("Asha", pharmacy, "Jodhpur", "12345", ""));
    assertRefused("LEAD_BEST_TIME", ask("Asha", pharmacy, "Jodhpur", "9876543210", ",\"bestTime\":\"MIDNIGHT\""));
    assertTrue(find(pharmacy, "") == null);
    assertRefused("LEAD_STATUS", send(HttpMethod.GET, PLATFORM + "?status=LOST", null, getHeader()));
    assertEquals(HttpStatus.NOT_FOUND,
        send(HttpMethod.PATCH, PLATFORM + "/999999", "{\"status\":\"CLOSED\"}", getHeader()).getStatusCode());
  }

  private static void assertRefused(String code, ResponseEntity<String> answer) {
    assertEquals(HttpStatus.BAD_REQUEST, answer.getStatusCode(), answer.getBody());
    assertEquals(code, json(answer.getBody()).path("errorCode").asText());
  }

  @Test
  void aProgramGetsTheSameAnswerAndNothingIsSaved() {
    String pharmacy = unique();
    ResponseEntity<String> sent = ask("Bot", pharmacy, "Jodhpur", "9876543210", ",\"website\":\"https://spam.example\"");
    assertEquals(HttpStatus.CREATED, sent.getStatusCode());
    assertEquals("{\"received\":true}", sent.getBody());
    assertTrue(find(pharmacy, "") == null);
  }

  @Test
  void onlyThePlatformAdminReadsOrChangesThem() {
    String pharmacy = unique();
    ask("Asha", pharmacy, "Jodhpur", "9876543210", "");
    String one = PLATFORM + "/" + find(pharmacy, "").path("id").asLong();
    HttpHeaders[] others = { null, storeBAdminHeader(), staff(STORE_A, "leads.store@lylac.test", "ADMIN_STORE"),
        customer("leads.customer@lylac.test", STORE_A).headers() };
    for (HttpHeaders who : others) {
      ResponseEntity<String> read = send(HttpMethod.GET, PLATFORM, null, who);
      assertTrue(read.getStatusCode().is4xxClientError(), "read: " + read.getStatusCode());
      assertFalse(String.valueOf(read.getBody()).contains("9876543210"));
      assertTrue(send(HttpMethod.PATCH, one, "{\"status\":\"CLOSED\"}", who).getStatusCode().is4xxClientError());
    }
    assertEquals("NEW", find(pharmacy, "").path("status").asText());
  }

  @Test
  void theListIsPagedNewestFirst() {
    String first = unique();
    String second = unique();
    ask("Asha", first, "Jodhpur", "9876543210", "");
    ask("Asha", second, "Jodhpur", "9876543210", "");
    JsonNode page = json(send(HttpMethod.GET, PLATFORM + "?count=1", null, getHeader()).getBody());
    assertEquals(1, page.path("leads").size());
    assertEquals(second, page.path("leads").get(0).path("pharmacyName").asText());
    assertTrue(page.path("recordsTotal").asLong() >= 2);
    assertEquals(page.path("recordsTotal").asLong(), page.path("totalPages").asLong());
  }
}
