package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import tools.jackson.databind.JsonNode;
import com.salesmanager.shop.application.ShopApplication;

/**
 * Support tickets (brand site plan, module 4.1): a visitor sends one and follows it with its number
 * and phone only; the platform admin answers it; nobody else reads it and nothing of it is logged.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ExtendWith(OutputCaptureExtension.class)
class SupportTicketIntegrationTest extends StorefrontTestSupport {

  private static final String TICKETS = "/api/v1/support/tickets";
  private static final String INBOX = "/api/v1/private/platform/support/tickets";

  private static Map<String, String> ticket(String... changes) {
    Map<String, String> body = new LinkedHashMap<>(Map.of("audience", "CUSTOMER", "topic", "ORDER", "name", "Asha",
        "phone", "+91 98765 43210", "message", "My strip was broken"));
    for (int i = 0; i < changes.length; i += 2) {
      body.put(changes[i], changes[i + 1]);
    }
    return body;
  }

  private static String body(Map<String, String> fields) {
    StringBuilder json = new StringBuilder("{");
    fields.forEach((key, value) -> json.append(json.length() > 1 ? "," : "").append('"').append(key).append("\":\"")
        .append(value).append('"'));
    return json.append('}').toString();
  }

  private ResponseEntity<String> post(Map<String, String> fields) {
    return send(HttpMethod.POST, TICKETS, body(fields), null);
  }

  private String sent(String... changes) {
    ResponseEntity<String> answer = post(ticket(changes));
    assertEquals(HttpStatus.CREATED, answer.getStatusCode(), answer.getBody());
    return json(answer.getBody()).path("number").asText();
  }

  private ResponseEntity<String> lookup(String number, String phone) {
    return send(HttpMethod.POST, TICKETS + "/lookup", body(Map.of("number", number, "phone", phone)), null);
  }

  private JsonNode inInbox(String number, String query) {
    ResponseEntity<String> list = send(HttpMethod.GET, INBOX + "?count=200" + query, null, getHeader());
    assertEquals(HttpStatus.OK, list.getStatusCode(), list.getBody());
    for (JsonNode ticket : json(list.getBody()).path("tickets")) {
      if (number.equals(ticket.path("number").asText())) {
        return ticket;
      }
    }
    return null;
  }

  private JsonNode change(String url, String body) {
    ResponseEntity<String> answer = send(HttpMethod.PATCH, url, body, getHeader());
    assertEquals(HttpStatus.OK, answer.getStatusCode(), answer.getBody());
    return json(answer.getBody());
  }

  @Test
  void aTicketGoesFromNewToResolvedAndTheVisitorSeesIt() {
    String number = sent("email", "asha@example.test", "orderNumber", "4001", "pharmacyName", "City Care");
    assertTrue(number.matches("LY-[2-9A-HJKMNP-Z]{8}"), number);
    assertEquals("NEW", json(lookup(number, "9876543210").getBody()).path("status").asText());

    JsonNode listed = inInbox(number, "&status=OPEN");
    assertTrue(listed.path("message").isNull(), "the list leaves the message out");
    assertFalse(listed.path("acknowledgeLate").asBoolean());
    assertTrue(listed.path("acknowledgeBy").asText().compareTo(listed.path("createdAt").asText()) > 0);
    assertTrue(listed.path("resolveBy").asText().compareTo(listed.path("acknowledgeBy").asText()) > 0);

    String one = INBOX + "/" + listed.path("id").asLong();
    JsonNode read = json(send(HttpMethod.GET, one, null, getHeader()).getBody());
    assertEquals("My strip was broken", read.path("message").asText());
    assertEquals("4001", read.path("orderNumber").asText());

    JsonNode answered = change(one, "{\"reply\":\"We asked the pharmacy.\",\"note\":\"Called City Care\"}");
    assertEquals("IN_PROGRESS", answered.path("status").asText());
    assertFalse(answered.path("acknowledgedAt").isNull());
    change(one, "{\"status\":\"WAITING\"}");
    assertFalse(change(one, "{\"status\":\"RESOLVED\"}").path("resolvedAt").isNull());
    assertTrue(inInbox(number, "&status=OPEN") == null);

    String seen = lookup(" " + number.toLowerCase() + " ", "098765 43210").getBody();
    JsonNode visitor = json(seen);
    assertEquals("RESOLVED", visitor.path("status").asText());
    assertEquals(1, visitor.path("replies").size());
    assertEquals("We asked the pharmacy.", visitor.path("replies").get(0).path("message").asText());
    for (String secret : new String[] { "9876543210", "asha@example.test", "Called City Care", "My strip was broken", "Asha" }) {
      assertFalse(seen.contains(secret), secret);
    }

    // opened again: it is no longer resolved, and it cannot become new
    assertTrue(change(one, "{\"status\":\"IN_PROGRESS\"}").path("resolvedAt").isNull());
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.PATCH, one, "{\"status\":\"NEW\"}", getHeader()).getStatusCode());
  }

  @Test
  void aWrongNumberAndAWrongPhoneAnswerTheSame() {
    String number = sent();
    ResponseEntity<String> wrongPhone = lookup(number, "9876543211");
    assertEquals(HttpStatus.NOT_FOUND, wrongPhone.getStatusCode());
    for (ResponseEntity<String> other : new ResponseEntity[] { lookup("LY-22222222", "9876543210"), lookup(number, "abc"), lookup("", "") }) {
      assertEquals(HttpStatus.NOT_FOUND, other.getStatusCode());
      assertEquals(wrongPhone.getBody(), other.getBody());
    }
  }

  @Test
  void numbersDoNotFollowEachOther() {
    String first = sent();
    String second = sent();
    assertNotEquals(first, second);
    assertNotEquals(first.substring(0, 7), second.substring(0, 7));
  }

  @Test
  void badInputIsRefusedByField() {
    assertRefused("TICKET_AUDIENCE", post(ticket("audience", "")));
    assertRefused("TICKET_TOPIC", post(ticket("topic", "WEATHER")));
    assertRefused("TICKET_NAME", post(ticket("name", " ")));
    assertRefused("TICKET_PHONE", post(ticket("phone", "12345")));
    assertRefused("TICKET_EMAIL", post(ticket("email", "asha")));
    assertRefused("TICKET_ORDER", post(ticket("orderNumber", "1".repeat(21))));
    assertRefused("TICKET_MESSAGE", post(ticket("message", "x".repeat(4001))));
    assertRefused("TICKET_STATUS", send(HttpMethod.GET, INBOX + "?status=LOST", null, getHeader()));
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, INBOX + "/999999", null, getHeader()).getStatusCode());
  }

  private static void assertRefused(String code, ResponseEntity<String> answer) {
    assertEquals(HttpStatus.BAD_REQUEST, answer.getStatusCode(), answer.getBody());
    assertEquals(code, json(answer.getBody()).path("errorCode").asText());
  }

  @Test
  void aProgramGetsANumberOfNoTicket() {
    String number = sent("website", "https://spam.example");
    assertEquals(HttpStatus.NOT_FOUND, lookup(number, "9876543210").getStatusCode());
    assertTrue(inInbox(number, "") == null);
  }

  @Test
  void onlyThePlatformAdminReadsOrAnswers() {
    String number = sent();
    String one = INBOX + "/" + inInbox(number, "").path("id").asLong();
    HttpHeaders[] others = { null, storeBAdminHeader(), staff(STORE_A, "tickets.store@lylac.test", "ADMIN_STORE"),
        customer("tickets.customer@lylac.test", STORE_A).headers() };
    for (HttpHeaders who : others) {
      for (String url : new String[] { INBOX, one }) {
        ResponseEntity<String> read = send(HttpMethod.GET, url, null, who);
        assertTrue(read.getStatusCode().is4xxClientError(), url + ": " + read.getStatusCode());
        assertFalse(String.valueOf(read.getBody()).contains("My strip"));
      }
      assertTrue(send(HttpMethod.PATCH, one, "{\"status\":\"RESOLVED\"}", who).getStatusCode().is4xxClientError());
    }
    assertEquals("NEW", inInbox(number, "").path("status").asText());
  }

  @Test
  void nothingTheVisitorTypedReachesTheLog(CapturedOutput log) {
    String number = sent("name", "Zebulon", "phone", "9123456789", "email", "zebulon@example.test", "message", "I take quetiapine");
    lookup(number, "9123456780");
    post(ticket("name", "Zebulon", "phone", "9123456789x", "message", "I take quetiapine"));
    post(ticket("email", "zebulon-at-example", "message", "I take quetiapine"));
    // a body that is not JSON: the reader's own message would quote it
    send(HttpMethod.POST, TICKETS, "{\"phone\":\"9123456789\",\"message\": quetiapine}", null);
    send(HttpMethod.POST, TICKETS, "{\"phone\":{\"quetiapine\":\"9123456789\"},\"message\":[\"quetiapine\"]}", null);
    for (String secret : new String[] { "Zebulon", "91234567", "zebulon", "quetiapine" }) {
      assertFalse(log.getAll().contains(secret), secret + " is in the log");
    }
  }
}
