package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R5 with the articles switch on (§9.4, ADR 0047): a draft or an article in review
 * is not found anywhere public; a checked reviewer approves and the author cannot approve their
 * own; a change to a published article keeps the public text until it is approved; an article
 * overdue for review is hidden; a pharmacy cannot change the library; blocks are plain text;
 * the ARTICLES home section takes published library articles only.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ArticleIntegrationTest extends StorefrontTestSupport {

  static final String ARTICLES_SWITCH = "lylac.storefront.features.articles";
  private static final String PLATFORM = "/api/v1/private/platform";

  @Autowired private DataSource dataSource;

  @BeforeEach
  void on() {
    System.setProperty(ARTICLES_SWITCH, "true");
  }

  @AfterEach
  void off() {
    System.clearProperty(ARTICLES_SWITCH);
  }

  private static String unique(String prefix) {
    return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
  }

  private static String body(String slug, String title, String author, String blocks) {
    return "{\"slug\":\"" + slug + "\",\"title\":\"" + title + "\",\"summary\":\"A short summary.\",\"category\":\"Using medicines safely\","
        + "\"author\":\"" + author + "\",\"blocks\":" + blocks + "}";
  }

  private static final String BLOCKS = "[{\"type\":\"HEADING\",\"text\":\"Why it matters\"},"
      + "{\"type\":\"PARAGRAPH\",\"text\":\"Plain words <b>not markup</b>.\"},"
      + "{\"type\":\"LIST\",\"items\":[\"One\",\"Two\"]},{\"type\":\"CALLOUT\",\"text\":\"Ask your pharmacist.\"}]";

  private long create(String slug, String title, String author) {
    ResponseEntity<String> r = send(HttpMethod.POST, PLATFORM + "/articles", body(slug, title, author, BLOCKS), getHeader());
    assertEquals(HttpStatus.CREATED, r.getStatusCode(), r.getBody());
    return json(r.getBody()).path("id").asLong();
  }

  private long reviewer(String name, boolean verified) {
    ResponseEntity<String> r = send(HttpMethod.POST, PLATFORM + "/reviewers",
        "{\"name\":\"" + name + "\",\"qualification\":\"B.Pharm\",\"registrationNo\":\"TEST-REG-" + name.hashCode()
            + "\",\"council\":\"Test council\",\"verified\":" + verified + ",\"active\":true}", getHeader());
    assertEquals(HttpStatus.CREATED, r.getStatusCode(), r.getBody());
    return json(r.getBody()).path("id").asLong();
  }

  /** A second platform admin, so the author is never the one who approves. */
  private HttpHeaders otherPlatformAdmin() {
    return staff(STORE_A, "articles.platform@lylac.test", "SUPERADMIN");
  }

  private int publicStatus(String slug) {
    return send(HttpMethod.GET, "/api/v1/articles/" + slug, null, null).getStatusCode().value();
  }

  private ResponseEntity<String> approve(long id, long reviewerId, HttpHeaders who) {
    return send(HttpMethod.POST, PLATFORM + "/articles/" + id + "/approve", "{\"reviewerId\":" + reviewerId + "}", who);
  }

  private static String code(ResponseEntity<String> r) {
    return json(r.getBody()).path("errorCode").asText();
  }

  @Test
  void aDraftIsPublishedOnlyAfterACheckedReviewerApprovesIt() {
    String slug = unique("label");
    long id = create(slug, "Reading a label", "Editorial team");
    assertEquals(404, publicStatus(slug), "a draft is not found");
    assertEquals(HttpStatus.CONFLICT, approve(id, reviewer(unique("Rev"), true), otherPlatformAdmin()).getStatusCode(),
        "only an article in review can be approved");

    assertEquals(HttpStatus.OK, send(HttpMethod.POST, PLATFORM + "/articles/" + id + "/submit", null, getHeader()).getStatusCode());
    assertEquals(404, publicStatus(slug), "an article in review is not found");

    ResponseEntity<String> unchecked = approve(id, reviewer(unique("Unchecked"), false), otherPlatformAdmin());
    assertEquals(HttpStatus.BAD_REQUEST, unchecked.getStatusCode());
    assertEquals("ARTICLE_REVIEWER", code(unchecked));
    // the admin who wrote it cannot approve it, nor can a reviewer named as the author
    long checked = reviewer(unique("Dr Checked"), true);
    assertEquals("ARTICLE_SELF_REVIEW", code(approve(id, checked, getHeader())));
    long sameName = reviewer("Editorial team", true);
    assertEquals("ARTICLE_SELF_REVIEW", code(approve(id, sameName, otherPlatformAdmin())));

    ResponseEntity<String> approved = approve(id, checked, otherPlatformAdmin());
    assertEquals(HttpStatus.OK, approved.getStatusCode(), approved.getBody());
    assertEquals("PUBLISHED", json(approved.getBody()).path("status").asText());

    ResponseEntity<String> page = send(HttpMethod.GET, "/api/v1/articles/" + slug, null, null);
    assertEquals(HttpStatus.OK, page.getStatusCode(), page.getBody());
    JsonNode article = json(page.getBody());
    assertTrue(article.path("reviewer").path("name").asText().startsWith("Dr Checked"));
    assertEquals("B.Pharm", article.path("reviewer").path("qualification").asText());
    assertFalse(hasFieldNamed(article, "registrationNo"), "the registration number is never public");
    assertEquals("/health/" + slug, article.path("canonicalPath").asText());
    assertEquals("Plain words <b>not markup</b>.", article.path("blocks").get(1).path("text").asText(), "blocks come back as text");
    boolean listed = false;
    for (JsonNode card : json(send(HttpMethod.GET, "/api/v1/articles?count=50", null, null).getBody()).path("articles")) {
      listed |= card.path("slug").asText().equals(slug);
      assertFalse(card.has("blocks"), "lists carry no bodies");
    }
    assertTrue(listed);
  }

  @Test
  void aChangeToAPublishedArticleKeepsThePublicTextUntilApproved() {
    String slug = unique("store");
    long id = create(slug, "Storing medicines", "Editorial team");
    send(HttpMethod.POST, PLATFORM + "/articles/" + id + "/submit", null, getHeader());
    long checked = reviewer(unique("Dr Keep"), true);
    assertEquals(HttpStatus.OK, approve(id, checked, otherPlatformAdmin()).getStatusCode());

    ResponseEntity<String> changed = send(HttpMethod.PUT, PLATFORM + "/articles/" + id,
        body(slug, "Storing medicines safely", "Editorial team", BLOCKS), getHeader());
    assertEquals(HttpStatus.OK, changed.getStatusCode(), changed.getBody());
    assertEquals("DRAFT", json(changed.getBody()).path("draftStatus").asText());
    assertEquals("Storing medicines", json(send(HttpMethod.GET, "/api/v1/articles/" + slug, null, null).getBody()).path("title").asText());

    send(HttpMethod.POST, PLATFORM + "/articles/" + id + "/submit", null, getHeader());
    assertEquals(HttpStatus.CONFLICT, send(HttpMethod.PUT, PLATFORM + "/articles/" + id,
        body(slug, "Another title", "Editorial team", BLOCKS), getHeader()).getStatusCode(), "changes with the reviewer are locked");
    assertEquals(HttpStatus.OK, approve(id, checked, otherPlatformAdmin()).getStatusCode());
    assertEquals("Storing medicines safely", json(send(HttpMethod.GET, "/api/v1/articles/" + slug, null, null).getBody()).path("title").asText());

    // archived articles leave the public pages; reopened ones start again as drafts
    assertEquals(HttpStatus.OK, send(HttpMethod.POST, PLATFORM + "/articles/" + id + "/archive", null, getHeader()).getStatusCode());
    assertEquals(404, publicStatus(slug));
    assertEquals("DRAFT", json(send(HttpMethod.POST, PLATFORM + "/articles/" + id + "/reopen", null, getHeader()).getBody()).path("status").asText());
  }

  @Test
  void anArticleIsDueForReviewAfter12MonthsAndHiddenAfter18() {
    String slug = unique("due");
    long id = create(slug, "Due article", "Editorial team");
    send(HttpMethod.POST, PLATFORM + "/articles/" + id + "/submit", null, getHeader());
    approve(id, reviewer(unique("Dr Due"), true), otherPlatformAdmin());
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);

    jdbc.update("update LYLAC_STOREFRONT.ARTICLE set REVIEWED_AT = ? where ID = ?", Timestamp.from(Instant.now().minus(400, ChronoUnit.DAYS)), id);
    assertEquals(200, publicStatus(slug));
    JsonNode staff = json(send(HttpMethod.GET, PLATFORM + "/articles/" + id, null, getHeader()).getBody());
    assertTrue(staff.path("dueForReview").asBoolean());
    assertFalse(staff.path("hidden").asBoolean());

    jdbc.update("update LYLAC_STOREFRONT.ARTICLE set REVIEWED_AT = ? where ID = ?", Timestamp.from(Instant.now().minus(560, ChronoUnit.DAYS)), id);
    assertEquals(404, publicStatus(slug), "hidden 18 months after review");
    assertTrue(json(send(HttpMethod.GET, PLATFORM + "/articles/" + id, null, getHeader()).getBody()).path("hidden").asBoolean());
  }

  @Test
  void aPharmacyCannotChangeTheLibraryAndBlocksAreChecked() {
    ensureStoreB();
    String slug = unique("rules");
    HttpHeaders storeAdmin = staff(STORE_A, "articles.store@a.test", "ADMIN_STORE");
    HttpHeaders content = staff(STORE_A, "articles.content@a.test", "ADMIN_CONTENT");
    for (HttpHeaders who : List.of(storeAdmin, content, storeBAdminHeader())) {
      assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.POST, PLATFORM + "/articles", body(slug, "T", "A", BLOCKS), who).getStatusCode());
      assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.GET, PLATFORM + "/articles", null, who).getStatusCode());
      assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.GET, PLATFORM + "/reviewers", null, who).getStatusCode());
    }
    SignedIn shopper = customer(slug + "@a.test", STORE_A);
    assertFalse(send(HttpMethod.GET, PLATFORM + "/articles", null, shopper.headers()).getStatusCode().is2xxSuccessful());

    assertEquals("ARTICLE_BLOCKS", code(send(HttpMethod.POST, PLATFORM + "/articles",
        body(slug, "T", "A", "[{\"type\":\"VIDEO\",\"text\":\"x\"}]"), getHeader())));
    assertEquals("ARTICLE_BLOCKS", code(send(HttpMethod.POST, PLATFORM + "/articles",
        body(slug, "T", "A", "[{\"type\":\"IMAGE\",\"src\":\"https://elsewhere.test/a.png\",\"alt\":\"x\"}]"), getHeader())));
    StringBuilder many = new StringBuilder("[");
    for (int i = 0; i < 101; i++) {
      many.append(i == 0 ? "" : ",").append("{\"type\":\"PARAGRAPH\",\"text\":\"p\"}");
    }
    assertEquals("ARTICLE_BLOCKS", code(send(HttpMethod.POST, PLATFORM + "/articles", body(slug, "T", "A", many + "]"), getHeader())));
    assertEquals("ARTICLE_SLUG", code(send(HttpMethod.POST, PLATFORM + "/articles", body("Not A Slug", "T", "A", BLOCKS), getHeader())));
    create(slug, "First", "A");
    assertEquals(HttpStatus.CONFLICT, send(HttpMethod.POST, PLATFORM + "/articles", body(slug, "Second", "A", BLOCKS), getHeader()).getStatusCode());
    // a stored block carries only its own fields
    ResponseEntity<String> extra = send(HttpMethod.POST, PLATFORM + "/articles", body(unique("extra"), "T", "A",
        "[{\"type\":\"PARAGRAPH\",\"text\":\"p\",\"onclick\":\"x\",\"html\":\"<b>\"}]"), getHeader());
    assertEquals(HttpStatus.CREATED, extra.getStatusCode(), extra.getBody());
    JsonNode stored = json(extra.getBody()).path("blocks").get(0);
    assertFalse(stored.has("onclick") || stored.has("html"), stored.toString());
  }

  @Test
  void theHomeSectionTakesPublishedLibraryArticlesOnly() throws Exception {
    String slug = unique("home");
    long draft = create(slug + "-draft", "Draft", "Editorial team");
    long live = create(slug, "Live", "Editorial team");
    send(HttpMethod.POST, PLATFORM + "/articles/" + live + "/submit", null, getHeader());
    approve(live, reviewer(unique("Dr Home"), true), otherPlatformAdmin());
    String url = "/api/v1/private/store/" + STORE_A + "/storefront?store=" + STORE_A;
    java.util.function.Function<Long, ResponseEntity<String>> save = id -> send(HttpMethod.PUT, url,
        JSON.writeValueAsString(Map.of("businessHours", List.of(), "homepageSections", List.of(Map.of("sectionType", "ARTICLES",
            "title", "Health reads", "active", true, "displayOrder", 0,
            "configuration", JSON.writeValueAsString(Map.of("v", 1, "articleIds", List.of(id), "limit", 3)))))), getHeader());
    ResponseEntity<String> refused = save.apply(draft);
    assertEquals(HttpStatus.BAD_REQUEST, refused.getStatusCode(), refused.getBody());
    assertTrue(refused.getBody().contains("published articles"), refused.getBody());
    ResponseEntity<String> saved = save.apply(live);
    assertEquals(HttpStatus.OK, saved.getStatusCode(), saved.getBody());

    JsonNode picked = json(send(HttpMethod.GET, "/api/v1/articles?ids=" + live + "," + draft, null, null).getBody());
    assertEquals(1, picked.path("articles").size(), "only the published one");
    // leave the store's page as other tests expect it
    send(HttpMethod.PUT, url, JSON.writeValueAsString(Map.of("businessHours", List.of(), "homepageSections", List.of())), getHeader());
  }
}
