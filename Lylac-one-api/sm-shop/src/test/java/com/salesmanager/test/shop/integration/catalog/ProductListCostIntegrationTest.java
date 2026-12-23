package com.salesmanager.test.shop.integration.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.category.Category;
import com.salesmanager.shop.model.catalog.category.PersistableCategory;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.shop.model.catalog.product.product.ProductSpecification;
import com.salesmanager.shop.model.entity.Entity;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Audit PERF-02: the cost of a product list page. It runs about the same number of SQL statements
 * whatever its size (no statement per listed product), and its JSON, about 1.8 KB per product, is
 * sent compressed to clients that accept gzip.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ProductListCostIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired
  private EntityManagerFactory entityManagerFactory;

  @Autowired
  private WebServerApplicationContext context;

  @Test
  void aLargerPageDoesNotRunAStatementPerProduct() {
    ensureProducts();
    long small = statementsFor(5);
    long large = statementsFor(40);
    assertTrue(large <= small + 5,
        "a page of 40 ran " + large + " statements, a page of 5 ran " + small);
  }

  @Test
  void aProductListIsSentCompressed() throws Exception {
    ensureProducts();
    String path = "/api/v1/products?store=" + Constants.DEFAULT_STORE + "&category=" + categoryId + "&count=40";
    HttpClient client = HttpClient.newHttpClient();
    URI uri = URI.create("http://localhost:" + context.getWebServer().getPort() + path);

    HttpResponse<byte[]> plain = client.send(HttpRequest.newBuilder(uri).GET().build(),
        HttpResponse.BodyHandlers.ofByteArray());
    HttpResponse<byte[]> gzip = client.send(HttpRequest.newBuilder(uri).header("Accept-Encoding", "gzip").GET().build(),
        HttpResponse.BodyHandlers.ofByteArray());

    assertEquals(200, gzip.statusCode());
    assertEquals("gzip", gzip.headers().firstValue("Content-Encoding").orElse("none"));
    byte[] unzipped = new GZIPInputStream(new ByteArrayInputStream(gzip.body())).readAllBytes();
    assertEquals(plain.body().length, unzipped.length, "same JSON");
    assertTrue(gzip.body().length * 4 < plain.body().length,
        "compressed " + gzip.body().length + " bytes of " + plain.body().length);
    // a client that does not ask for gzip gets plain JSON
    assertTrue(plain.headers().firstValue("Content-Encoding").isEmpty());
  }

  private static boolean productsCreated;

  private void ensureProducts() {
    if (productsCreated) {
      return;
    }
    Category category = createCategory("perf02cat");
    for (int i = 0; i < 40; i++) {
      PersistableProduct product = product("perf02-" + i);
      List<Category> categories = new ArrayList<>();
      categories.add(category);
      product.setCategories(categories);
      ProductSpecification specifications = new ProductSpecification();
      specifications.setManufacturer(
          com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer.DEFAULT_MANUFACTURER);
      product.setProductSpecifications(specifications);
      product.setAvailable(true);
      product.setPrice(java.math.BigDecimal.TEN);
      product.setQuantity(10);
      ResponseEntity<Entity> created = testRestTemplate.postForEntity(
          "/api/v1/private/product?store=" + Constants.DEFAULT_STORE, new HttpEntity<>(product, getHeader()), Entity.class);
      assertEquals(HttpStatus.CREATED, created.getStatusCode());
    }
    productsCreated = true;
  }

  private long statementsFor(int count) {
    String path = "/api/v1/products?store=" + Constants.DEFAULT_STORE + "&category=" + categoryId + "&count=" + count;
    // warm up once, so lazy lookups that are cached per application do not count
    testRestTemplate.getForEntity(path, String.class);
    Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    statistics.setStatisticsEnabled(true);
    statistics.clear();
    ResponseEntity<String> response = testRestTemplate.getForEntity(path, String.class);
    long statements = statistics.getPrepareStatementCount();
    statistics.setStatisticsEnabled(false);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    JsonNode products = JSON.readTree(response.getBody()).path("products");
    assertEquals(count, products.size(), "listed products");
    return statements;
  }

  private static Long categoryId;

  private Category createCategory(String code) {
    PersistableCategory category = category(code, "perf02");
    ResponseEntity<PersistableCategory> response = testRestTemplate.postForEntity(
        "/api/v1/private/category?store=" + Constants.DEFAULT_STORE, new HttpEntity<>(category, getHeader()),
        PersistableCategory.class);
    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    categoryId = response.getBody().getId();
    return response.getBody();
  }
}
