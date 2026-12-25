package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer;
import com.salesmanager.shop.model.catalog.category.Category;
import com.salesmanager.shop.model.catalog.category.PersistableCategory;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.shop.model.catalog.product.product.ProductSpecification;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Shared set-up for the storefront plan's tests (releases R0 to R6): products, categories and
 * brands in either test store, and signed-in customers. Every new route is tested with two stores
 * and two customers.
 */
public abstract class StorefrontTestSupport extends ServicesTestSupport {

  protected static final ObjectMapper JSON = new ObjectMapper();

  /** A signed-in customer: their bearer headers and their id. */
  public record SignedIn(HttpHeaders headers, long id) {}

  protected SignedIn customer(String email, String store) {
    Map<String, Object> body = Map.of("emailAddress", email, "password", "Storefront1pass", "gender", "F",
        "language", "en", "storeCode", store,
        "billing", Map.of("firstName", "Asha Rani", "lastName", "Verma", "country", "IN",
            "phone", "9812345678", "address", "12 Lake Road", "city", "Jodhpur", "postalCode", "342001"));
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + store,
        body, String.class);
    assertTrue(response.getStatusCode().is2xxSuccessful(), response.getBody());
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.setBearerAuth(json(response.getBody()).path("token").asText());
    ResponseEntity<String> profile = send(HttpMethod.GET, "/api/v1/auth/customer/profile?store=" + store, null,
        headers);
    assertEquals(HttpStatus.OK, profile.getStatusCode(), profile.getBody());
    return new SignedIn(headers, json(profile.getBody()).path("id").asLong());
  }

  protected long createCategory(String code, String store, HttpHeaders headers) {
    PersistableCategory category = category(code, code);
    ResponseEntity<PersistableCategory> response = testRestTemplate.exchange("/api/v1/private/category?store=" + store,
        HttpMethod.POST, new HttpEntity<>(category, headers), PersistableCategory.class);
    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    return response.getBody().getId();
  }

  /**
   * Creates the brand if it is new, and answers its id either way. It looks first: a refused
   * duplicate insert can roll back the id sequence and make a later, unrelated insert collide.
   */
  protected long createManufacturer(String code, String store, HttpHeaders headers) {
    Long existing = manufacturerId(code, store);
    if (existing != null) {
      return existing;
    }
    ResponseEntity<String> created = testRestTemplate.exchange("/api/v1/private/manufacturer?store=" + store,
        HttpMethod.POST, new HttpEntity<>(manufacturer(code), headers), String.class);
    assertTrue(created.getStatusCode().is2xxSuccessful(), created.getBody());
    Long id = manufacturerId(code, store);
    if (id == null) {
      throw new AssertionError("manufacturer " + code + " not listed in " + store);
    }
    return id;
  }

  private Long manufacturerId(String code, String store) {
    JsonNode brands = json(testRestTemplate
        .getForEntity("/api/v1/manufacturers?store=" + store + "&count=100", String.class).getBody());
    for (JsonNode m : brands.path("manufacturers")) {
      if (code.equals(m.path("code").asText())) {
        return m.path("id").asLong();
      }
    }
    return null;
  }

  /** A published product with stock, in the given store and category; answers its id. */
  protected long createProduct(String store, HttpHeaders headers, String sku, long categoryId, int price) {
    return createProduct(store, headers, sku, categoryId, Manufacturer.DEFAULT_MANUFACTURER, price, true);
  }

  protected long createProduct(String store, HttpHeaders headers, String sku, long categoryId,
      String manufacturerCode, int price, boolean available) {
    createManufacturer(manufacturerCode, store, headers);
    PersistableProduct product = product(sku);
    product.setSku(sku);
    product.setVisible(available);
    product.setAvailable(available);
    product.setQuantity(50);
    product.setPrice(new BigDecimal(price));
    product.getInventory().setQuantity(50);
    product.getInventory().getPrice().setPrice(new BigDecimal(price));
    product.getInventory().getPrice().setDiscountedPrice(null);
    Category category = new Category();
    category.setId(categoryId);
    List<Category> categories = new ArrayList<>();
    categories.add(category);
    product.setCategories(categories);
    ProductSpecification specifications = new ProductSpecification();
    specifications.setManufacturer(manufacturerCode);
    product.setProductSpecifications(specifications);
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/product?store=" + store,
        HttpMethod.POST, new HttpEntity<>(product, headers), String.class);
    assertEquals(HttpStatus.CREATED, response.getStatusCode(), response.getBody());
    return json(response.getBody()).path("id").asLong();
  }

  /** Saves the product's pharmacy details: whether it needs a prescription, and its schedule. */
  protected void classify(long productId, String store, HttpHeaders headers, boolean prescription, String schedule) {
    String body = "{\"prescriptionRequired\":" + prescription
        + (schedule == null ? "" : ",\"drugSchedule\":\"" + schedule + "\"") + "}";
    HttpHeaders all = new HttpHeaders();
    all.addAll(headers);
    all.setContentType(MediaType.APPLICATION_JSON);
    ResponseEntity<String> response = testRestTemplate.exchange(
        "/api/v1/private/product/" + productId + "/pharmacy?store=" + store, HttpMethod.PUT,
        new HttpEntity<>(body, all), String.class);
    assertTrue(response.getStatusCode().is2xxSuccessful(), response.getBody());
  }

  /** A store user with one role group (ADMIN_STORE, ADMIN_CATALOGUE, ADMIN_CONTENT, ADMIN_ORDER...). */
  protected HttpHeaders staff(String store, String userName, String group) {
    if (!userExists(store, userName)) {
      com.salesmanager.shop.model.user.PersistableUser user = new com.salesmanager.shop.model.user.PersistableUser();
      user.setUserName(userName);
      user.setEmailAddress(userName);
      user.setFirstName("Store");
      user.setLastName("Staff");
      user.setDefaultLanguage("en");
      user.setPassword("Staff1pass");
      user.setRepeatPassword("Staff1pass");
      user.setStore(store);
      user.setActive(true);
      user.getGroups().add(new com.salesmanager.shop.model.security.PersistableGroup(group));
      ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/?store=" + store,
          HttpMethod.POST, new HttpEntity<>(user, getHeader()), String.class);
      assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    }
    return getHeader(userName, "Staff1pass");
  }

  protected ResponseEntity<String> send(HttpMethod method, String path, String body, HttpHeaders headers) {
    HttpHeaders all = new HttpHeaders();
    if (headers != null) {
      all.addAll(headers);
    }
    if (body != null && all.getContentType() == null) {
      all.setContentType(MediaType.APPLICATION_JSON);
    }
    return testRestTemplate.exchange(path, method, new HttpEntity<>(body, all), String.class);
  }

  protected static JsonNode json(String body) {
    return JSON.readTree(body == null ? "null" : body);
  }

  /** True when the JSON holds a field of this name anywhere, at any depth. */
  protected static boolean hasFieldNamed(JsonNode node, String name) {
    if (node == null) {
      return false;
    }
    if (node.isObject()) {
      for (String field : node.propertyNames()) {
        if (field.equalsIgnoreCase(name) || hasFieldNamed(node.get(field), name)) {
          return true;
        }
      }
    } else if (node.isArray()) {
      for (JsonNode item : node) {
        if (hasFieldNamed(item, name)) {
          return true;
        }
      }
    }
    return false;
  }
}
