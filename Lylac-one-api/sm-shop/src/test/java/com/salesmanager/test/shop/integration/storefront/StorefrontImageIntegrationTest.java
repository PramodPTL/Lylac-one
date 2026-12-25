package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.category.PersistableCategory;
import com.salesmanager.shop.store.facade.storefront.StorefrontImageNames;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R1 (§12): uploads keep unique names and say where the picture is served, store
 * roles may upload, category pictures and brand logos belong to their own store, and a missing
 * picture answers 404.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StorefrontImageIntegrationTest extends StorefrontTestSupport {

  @Test
  void twoUploadsOfOneNameAreKeptApartAndServed() throws Exception {
    JsonNode first = upload("banner.jpg", getHeader(), STORE_A);
    JsonNode second = upload("banner.jpg", getHeader(), STORE_A);

    assertTrue(first.path("success").asBoolean(), first.toString());
    String name = first.path("name").asText();
    assertTrue(StorefrontImageNames.isUnique(name), name);
    assertTrue(name.endsWith("-banner.jpg"), name);
    assertNotEquals(name, second.path("name").asText());
    String path = first.path("path").asText();
    assertEquals("/static/files/" + STORE_A + "/IMAGE/" + name, path);
    assertFalse(path.startsWith("http"), "a path, not a full web address");

    ResponseEntity<byte[]> served = testRestTemplate.getForEntity(path, byte[].class);
    assertEquals(HttpStatus.OK, served.getStatusCode());
    assertEquals(image().length, served.getBody().length);
    String cache = served.getHeaders().getCacheControl();
    assertTrue(cache != null && cache.contains("immutable") && cache.contains("max-age=31536000"), cache);
  }

  @Test
  void aStoreRoleMayUploadAndAnOrderRoleMayNot() throws Exception {
    HttpHeaders storeRole = staff(STORE_A, "r1-store-role@default.test", "ADMIN_STORE");
    HttpHeaders orderRole = staff(STORE_A, "r1-order-role@default.test", "ADMIN_ORDER");

    assertTrue(upload("logo.png", storeRole, STORE_A).path("success").asBoolean());
    ResponseEntity<String> refused = multipart("/api/v1/private/content/images/add?store=" + STORE_A,
        contentForm("logo.png"), orderRole);
    assertEquals(HttpStatus.FORBIDDEN, refused.getStatusCode(), refused.getBody());
  }

  @Test
  void aCategoryPictureIsSavedForItsOwnStoreOnly() throws Exception {
    ensureStoreB();
    long category = createCategory("r1-image-cat", STORE_A, getHeader());

    ResponseEntity<String> otherStore = multipart("/api/v1/private/category/" + category + "/image?store=" + STORE_B,
        fileForm("cat.jpg"), storeBAdminHeader());
    assertEquals(HttpStatus.NOT_FOUND, otherStore.getStatusCode(), otherStore.getBody());
    ResponseEntity<String> wrongStoreParam = multipart(
        "/api/v1/private/category/" + category + "/image?store=" + STORE_A, fileForm("cat.jpg"), storeBAdminHeader());
    assertFalse(wrongStoreParam.getStatusCode().is2xxSuccessful(), wrongStoreParam.getBody());

    ResponseEntity<String> saved = multipart("/api/v1/private/category/" + category + "/image?store=" + STORE_A,
        fileForm("cat.jpg"), getHeader());
    assertEquals(HttpStatus.CREATED, saved.getStatusCode(), saved.getBody());
    String path = json(saved.getBody()).path("path").asText();
    assertTrue(path.startsWith("/static/files/" + STORE_A + "/IMAGE/"), path);

    JsonNode categories = json(testRestTemplate.getForEntity("/api/v1/category?store=" + STORE_A + "&count=100",
        String.class).getBody());
    boolean found = false;
    for (JsonNode c : categories.path("categories")) {
      if (c.path("id").asLong() == category) {
        assertEquals(path, c.path("image").asText(), c.toString());
        found = true;
      }
    }
    assertTrue(found, categories.toString());
  }

  @Test
  void savingTheCategoryFormAgainKeepsItsPicture() throws Exception {
    HttpHeaders admin = getHeader();
    long category = createCategory("r1-image-keep", STORE_A, admin);
    ResponseEntity<String> saved = multipart("/api/v1/private/category/" + category + "/image?store=" + STORE_A,
        fileForm("keep.jpg"), admin);
    String path = json(saved.getBody()).path("path").asText();

    PersistableCategory form = category("r1-image-keep", "r1-image-keep");
    form.setId(category);
    ResponseEntity<String> updated = testRestTemplate.exchange("/api/v1/private/category/" + category + "?store=" + STORE_A,
        HttpMethod.PUT, new HttpEntity<>(form, admin), String.class);
    assertTrue(updated.getStatusCode().is2xxSuccessful(), updated.getBody());

    JsonNode read = json(testRestTemplate.getForEntity("/api/v1/category/id/" + category + "?store=" + STORE_A,
        String.class).getBody());
    assertEquals(path, read.path("image").asText(), read.toString());
  }

  @Test
  void aBrandLogoIsSavedForItsOwnStoreOnly() throws Exception {
    ensureStoreB();
    long brand = createManufacturer("r1-image-brand", STORE_A, getHeader());

    ResponseEntity<String> otherStore = multipart("/api/v1/private/manufacturer/" + brand + "/image?store=" + STORE_B,
        fileForm("brand.png"), storeBAdminHeader());
    assertEquals(HttpStatus.NOT_FOUND, otherStore.getStatusCode(), otherStore.getBody());

    ResponseEntity<String> saved = multipart("/api/v1/private/manufacturer/" + brand + "/image?store=" + STORE_A,
        fileForm("brand.png"), getHeader());
    assertEquals(HttpStatus.CREATED, saved.getStatusCode(), saved.getBody());
    String path = json(saved.getBody()).path("path").asText();

    JsonNode brands = json(testRestTemplate.getForEntity("/api/v1/manufacturers?store=" + STORE_A + "&count=100",
        String.class).getBody());
    boolean found = false;
    for (JsonNode m : brands.path("manufacturers")) {
      if (m.path("id").asLong() == brand) {
        assertEquals(path, m.path("image").asText(), m.toString());
        found = true;
      }
    }
    assertTrue(found, brands.toString());
  }

  @Test
  void aMissingPictureIsNotFound() {
    ResponseEntity<byte[]> missing = testRestTemplate.getForEntity(
        "/static/files/" + STORE_A + "/IMAGE/000000000000-never-uploaded.jpg", byte[].class);
    assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());
  }

  private JsonNode upload(String name, HttpHeaders headers, String store) throws Exception {
    ResponseEntity<String> response = multipart("/api/v1/private/content/images/add?store=" + store,
        contentForm(name), headers);
    assertEquals(HttpStatus.CREATED, response.getStatusCode(), response.getBody());
    return json(response.getBody());
  }

  private MultiValueMap<String, Object> contentForm(String name) throws Exception {
    MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
    form.add("qqfile", part(name));
    form.add("qquuid", "uuid-" + name);
    form.add("qqfilename", name);
    return form;
  }

  private MultiValueMap<String, Object> fileForm(String name) throws Exception {
    MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
    form.add("file", part(name));
    return form;
  }

  private HttpEntity<ByteArrayResource> part(String name) throws Exception {
    byte[] bytes = name.endsWith(".png") ? png() : image();
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(name.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG);
    return new HttpEntity<>(new ByteArrayResource(bytes) {
      @Override
      public String getFilename() {
        return name;
      }
    }, headers);
  }

  private ResponseEntity<String> multipart(String path, MultiValueMap<String, Object> form, HttpHeaders auth) {
    HttpHeaders headers = new HttpHeaders();
    headers.addAll(auth);
    headers.setContentType(MediaType.MULTIPART_FORM_DATA);
    return testRestTemplate.exchange(path, HttpMethod.POST, new HttpEntity<>(form, headers), String.class);
  }

  private static byte[] image() throws Exception {
    return Files.readAllBytes(Path.of(StorefrontImageIntegrationTest.class.getResource("/image.jpg").toURI()));
  }

  /** The smallest valid PNG: one transparent pixel. */
  private static byte[] png() {
    return java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=");
  }
}
