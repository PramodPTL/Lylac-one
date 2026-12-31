package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.shop.model.user.PersistableUser;
import com.salesmanager.shop.store.security.PrivateWriteRoles;
import com.salesmanager.shop.store.security.PublicWriteThrottle;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/** The role matrix of ADR 0040 on the real routes. */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class PrivateWriteRolesIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Roles1pass";

  /** One write of each job, and the only limited role that may make it. */
  private static final Map<String, String> JOBS = Map.of(
      "POST /api/v1/private/product/type", "ADMIN_CATALOGUE",
      "POST /api/v1/private/content/page", "ADMIN_CONTENT",
      "POST /api/v1/private/tax/class", "ADMIN_STORE",
      "POST /api/v1/private/modules/payment", "ADMIN_STORE",
      "POST /api/v1/private/orders/999999/refund", "ADMIN_ORDER");

  private static final List<String> LIMITED_ROLES = List.of("ADMIN_CATALOGUE", "ADMIN_CONTENT", "ADMIN_STORE",
      "ADMIN_ORDER");

  /**
   * Every private read without a rule in {@link PrivateWriteRoles#guardsRead}, and the limited roles that may
   * make it on their own store. ANY is ADR 0040's "other private reads check the store only"; the rest is what
   * the handlers already ask for. NONE leaves the platform, store and retailer admins, or fewer. A new read
   * fails the test until it is listed here or guarded, so nobody opens one to every role without noticing.
   */
  private static final String UNGUARDED_READS = """
      ANY       /api/v1/private/catalog/unique
      ANY       /api/v1/private/catalog/{id}
      ANY       /api/v1/private/catalog/{id}/entry
      ANY       /api/v1/private/catalogs
      ANY       /api/v1/private/category/unique
      ANY       /api/v1/private/content/any/{code}
      ANY       /api/v1/private/content/box/{code}/exists
      ANY       /api/v1/private/content/boxes
      ANY       /api/v1/private/content/boxes/{code}
      ANY       /api/v1/private/content/folder
      ANY       /api/v1/private/content/list
      ANY       /api/v1/private/content/page/{code}/exists
      ANY       /api/v1/private/content/pages
      ANY       /api/v1/private/contents/any
      ANY       /api/v1/private/customer/profile
      ANY       /api/v1/private/manufacturer/unique
      ANY       /api/v1/private/manufacturers
      ANY       /api/v1/private/marketplace/{store}
      ANY       /api/v1/private/merchant/{code}/children
      NONE      /api/v1/private/merchant/{code}/stores
      ORDER     /api/v1/private/orders
      ORDER     /api/v1/private/orders/{id}
      ORDER     /api/v1/private/orders/{id}/history
      ORDER     /api/v1/private/orders/{id}/payment/nextTransaction
      ORDER     /api/v1/private/orders/{id}/payment/transactions
      CATALOGUE /api/v1/private/pharmacy/schedules
      ANY       /api/v1/private/product/groups
      ANY       /api/v1/private/product/inventory
      ANY       /api/v1/private/product/option/unique
      ANY       /api/v1/private/product/option/value/unique
      ANY       /api/v1/private/product/option/value/{id}
      ANY       /api/v1/private/product/option/{id}
      ANY       /api/v1/private/product/options
      ANY       /api/v1/private/product/options/values
      ANY       /api/v1/private/product/property/set
      ANY       /api/v1/private/product/property/set/unique
      ANY       /api/v1/private/product/property/set/{id}
      ANY       /api/v1/private/product/type/unique
      ANY       /api/v1/private/product/type/{id}
      ANY       /api/v1/private/product/types
      ANY       /api/v1/private/product/unique
      ANY       /api/v1/private/product/{id}/attribute/{attributeId}
      ANY       /api/v1/private/product/{id}/attributes
      CATALOGUE /api/v1/private/product/{id}/pharmacy
      ANY       /api/v1/private/product/{id}/related
      ANY       /api/v1/private/product/{productId}/inventory/{id}
      ANY       /api/v1/private/product/{sku}/inventory
      ANY       /api/v1/private/product/{sku}/inventory/{inventoryId}/price
      ANY       /api/v1/private/product/{sku}/price/{priceId}
      ANY       /api/v1/private/product/{sku}/prices
      NONE      /api/v1/private/store/slug/availability
      ANY       /api/v1/private/store/unique
      NONE      /api/v1/private/store/{code}
      STORE     /api/v1/private/store/{code}/delivery
      NONE      /api/v1/private/store/{code}/details
      NONE      /api/v1/private/store/{code}/directory
      ANY       /api/v1/private/store/{code}/marketing
      ORDER     /api/v1/private/store/{code}/statistics
      CATALOGUE /api/v1/private/store/{code}/stock/settings
      STORE     /api/v1/private/store/{code}/storefront
      ANY       /api/v1/private/storefront/classification
      NONE      /api/v1/private/stores
      NONE      /api/v1/private/stores/names
      ANY       /api/v1/private/tax/class
      ANY       /api/v1/private/tax/class/unique
      ANY       /api/v1/private/tax/class/{code}
      ANY       /api/v1/private/tax/rate/unique
      ANY       /api/v1/private/tax/rate/{id}
      ANY       /api/v1/private/tax/rates
      ANY       /api/v1/private/user/profile
      NONE      /api/v1/private/users
      NONE      /api/v1/private/users/{id}
      ANY       /api/v1/sec/private/groups
      ANY       /api/v1/sec/private/permissions
      ANY       /api/v1/sec/private/{group}/permissions
      CATALOGUE /api/v2/private/product/productVariantGroup/{id}
      ANY       /api/v2/private/product/variation/unique
      ANY       /api/v2/private/product/variation/{variationId}
      ANY       /api/v2/private/product/variations
      ANY       /api/v2/private/product/{id}
      CATALOGUE /api/v2/private/product/{id}/productVariantGroup
      CATALOGUE /api/v2/private/product/{id}/variant/{sku}/unique
      ANY       /api/v2/private/product/{id}/variant/{variantId}
      ANY       /api/v2/private/product/{id}/variants
      """;

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  private RequestMappingHandlerMapping handlers;

  @Test
  void eachLimitedRoleWritesOnlyItsOwnJob() {
    ensureStoreB();
    for (String role : LIMITED_ROLES) {
      HttpHeaders caller = member(role);
      for (Map.Entry<String, String> job : JOBS.entrySet()) {
        String[] route = job.getKey().split(" ");
        ResponseEntity<String> response = testRestTemplate.exchange(route[1] + "?store=" + STORE_B,
            HttpMethod.valueOf(route[0]), new HttpEntity<>("{}", caller), String.class);
        String what = role + " " + job.getKey() + " -> " + response.getStatusCode() + " " + response.getBody();
        if (role.equals(job.getValue())) {
          assertNotEquals(403, response.getStatusCode().value(), what);
          assertNotEquals(401, response.getStatusCode().value(), what);
        } else {
          assertEquals(403, response.getStatusCode().value(), what);
        }
      }
    }
  }

  @Test
  void theStoreAdminMayDoEveryJob() {
    ensureStoreB();
    HttpHeaders caller = storeBAdminHeader();
    for (String job : JOBS.keySet()) {
      String[] route = job.split(" ");
      int status = testRestTemplate.exchange(route[1] + "?store=" + STORE_B, HttpMethod.valueOf(route[0]),
          new HttpEntity<>("{}", caller), String.class).getStatusCode().value();
      assertTrue(status != 401 && status != 403, job + " -> " + status);
    }
  }

  @Test
  void onlyStoreRolesReadPaymentAndShippingSettings() {
    ensureStoreB();
    List<String> reads = List.of("/api/v1/private/modules/payment", "/api/v1/private/modules/payment/moneyorder",
        "/api/v1/private/modules/shipping", "/api/v1/private/shipping/origin",
        "/api/v1/private/shipping/packages", "/api/v1/private/configurations/payment");
    for (String role : LIMITED_ROLES) {
      HttpHeaders caller = member(role);
      for (String path : reads) {
        int status = testRestTemplate.exchange(path + "?store=" + STORE_B, HttpMethod.GET,
            new HttpEntity<>(caller), String.class).getStatusCode().value();
        if (role.equals("ADMIN_STORE")) {
          assertTrue(status != 401 && status != 403, role + " " + path + " -> " + status);
        } else {
          assertEquals(403, status, role + " " + path);
        }
      }
    }
    for (String path : reads) {
      int status = testRestTemplate.exchange(path + "?store=" + STORE_B, HttpMethod.GET,
          new HttpEntity<>(storeBAdminHeader()), String.class).getStatusCode().value();
      assertTrue(status != 401 && status != 403, path + " -> " + status);
    }
  }

  /** ADR 0057: who bought what, and how to reach them, is for the people who handle orders. */
  @Test
  void onlyOrderRolesReadCustomers() {
    ensureStoreB();
    List<String> reads = List.of("/api/v1/private/customers", "/api/v1/private/customer/999999",
        "/api/v1/private/orders/customers/999999", "/api/v1/private/orders/payment/capturable");
    for (String path : reads) {
      for (String role : LIMITED_ROLES) {
        int status = testRestTemplate.exchange(path + "?store=" + STORE_B, HttpMethod.GET,
            new HttpEntity<>(member(role)), String.class).getStatusCode().value();
        if (role.equals("ADMIN_ORDER")) {
          assertTrue(status != 401 && status != 403, role + " " + path + " -> " + status);
        } else {
          assertEquals(403, status, role + " " + path);
        }
      }
      int admin = testRestTemplate.exchange(path + "?store=" + STORE_B, HttpMethod.GET,
          new HttpEntity<>(storeBAdminHeader()), String.class).getStatusCode().value();
      assertTrue(admin != 401 && admin != 403, path + " -> " + admin);
    }
  }

  @Test
  void everyPrivateReadIsClassifiedAndAnswersOnlyItsRoles() {
    ensureStoreB();
    Map<String, List<String>> expected = new TreeMap<>();
    UNGUARDED_READS.lines().map(String::trim).filter(line -> !line.isEmpty()).forEach(line -> {
      String[] parts = line.split("\\s+");
      expected.put(parts[1], LIMITED_ROLES.stream().filter(role -> parts[0].equals("ANY")
          || List.of(parts[0].split("\\+")).contains(role.replace("ADMIN_", ""))).toList());
    });
    Set<String> unguarded = new TreeSet<>();
    Set<String> guarded = new TreeSet<>();
    handlers.getHandlerMethods().keySet().forEach(info -> info.getPatternValues().forEach(pattern -> {
      String path = pattern.startsWith("/") ? pattern : "/" + pattern;
      Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
      if ((methods.isEmpty() || methods.contains(RequestMethod.GET)) && path.matches("/api/v\\d/(sec/)?private/.*")
          && !path.startsWith("/api/v1/private/erp/")) {
        (PrivateWriteRoles.guardsRead(path) ? guarded : unguarded).add(path);
      }
    }));
    assertEquals(expected.keySet(), unguarded, "private reads that are neither guarded nor listed in UNGUARDED_READS");
    guarded.forEach(path -> expected.put(path,
        LIMITED_ROLES.stream().filter(PrivateWriteRoles.rolesFor(path)::contains).toList()));

    List<String> wrong = new ArrayList<>();
    for (String role : LIMITED_ROLES) {
      HttpHeaders caller = member(role);
      caller.setAccept(List.of(MediaType.APPLICATION_JSON));
      expected.forEach((path, roles) -> {
        String url = path.replaceAll("\\{(store|storeCode|merchant)\\}|(?<=/(store|merchant)/)\\{code\\}", STORE_B)
            .replace("{group}", "ADMIN").replaceAll("\\{[^/]+\\}", "999999")
            + "?code=none&slug=none&productId=999999&store=" + STORE_B;
        int status = testRestTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(caller), String.class)
            .getStatusCode().value();
        if (roles.contains(role) == (status == 401 || status == 403)) {
          wrong.add(role + " " + path + " -> " + status);
        }
      });
    }
    assertEquals(List.of(), wrong);
  }

  /** ADR 0040 gives shipping to ADMIN_STORE; these handlers used to refuse that role by themselves. */
  @Test
  void theStoreRoleManagesShippingAndTheOtherLimitedRolesDoNot() {
    ensureStoreB();
    String origin = "{\"address\":\"1 Test Road\",\"city\":\"Bengaluru\",\"postalCode\":\"560001\",\"country\":\"IN\","
        + "\"stateProvince\":\"KA\",\"active\":true}";
    String box = "{\"code\":\"rolebox\",\"type\":\"BOX\",\"shippingWeight\":1,\"shippingMaxWeight\":5,"
        + "\"shippingLength\":10,\"shippingHeight\":10,\"shippingWidth\":10,\"shippingQuantity\":1,\"treshold\":1}";
    String shipping = "/api/v1/private/shipping/";
    List<String[]> calls = List.of(
        new String[] { "POST", "origin", origin }, new String[] { "GET", "origin", null },
        new String[] { "POST", "package", box }, new String[] { "PUT", "package/rolebox", box },
        new String[] { "GET", "package/rolebox", null }, new String[] { "GET", "packages", null },
        new String[] { "DELETE", "package/rolebox", null },
        new String[] { "POST", "expedition", "{\"iternationalShipping\":false,\"taxOnShipping\":false,\"shipToCountry\":[\"IN\"]}" },
        new String[] { "GET", "expedition", null });
    for (String role : LIMITED_ROLES) {
      HttpHeaders caller = member(role);
      for (String[] call : calls) {
        ResponseEntity<String> own = testRestTemplate.exchange(shipping + call[1] + "?store=" + STORE_B,
            HttpMethod.valueOf(call[0]), new HttpEntity<>(call[2], caller), String.class);
        String what = role + " " + call[0] + " " + call[1] + " -> " + own.getStatusCode() + " " + own.getBody();
        if (role.equals("ADMIN_STORE")) {
          assertTrue(own.getStatusCode().is2xxSuccessful(), what);
          int other = testRestTemplate.exchange(shipping + call[1] + "?store=" + STORE_A, HttpMethod.valueOf(call[0]),
              new HttpEntity<>(call[2], caller), String.class).getStatusCode().value();
          assertTrue(other == 401 || other == 403, "another store: " + role + " " + call[0] + " " + call[1] + " -> " + other);
        } else {
          assertEquals(403, own.getStatusCode().value(), what);
        }
      }
    }
  }

  /** A new admin write has to be given a rule: an unlisted one is silently admin-only otherwise. */
  @Test
  void everyPrivateWriteHasARule() {
    List<String> unlisted = new ArrayList<>();
    handlers.getHandlerMethods().keySet().forEach(info -> info.getPatternValues().forEach(pattern -> {
      Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
      boolean writes = methods.isEmpty() || methods.stream().anyMatch(method -> method != RequestMethod.GET);
      String path = pattern.startsWith("/") ? pattern : "/" + pattern;
      if (writes && path.matches("/api/v\\d/private/.*") && !path.startsWith("/api/v1/private/erp/")
          && !path.equals("/api/v1/private/login") && PrivateWriteRoles.ruleFor(path).isEmpty()) {
        unlisted.add(methods + " " + path);
      }
    }));
    assertEquals(List.of(), unlisted);
  }

  /**
   * Store isolation across every admin write: store B's admin names the default store and gets nothing
   * done. Ids and bodies are placeholders, so this catches a handler that never checks the store, not one
   * that checks the store and then trusts an id; those need their own tests with real records.
   */
  @Test
  void noPrivateWriteSucceedsAgainstAnotherStore() {
    ensureStoreB();
    HttpHeaders caller = storeBAdminHeader();
    List<String> succeeded = new ArrayList<>();
    handlers.getHandlerMethods().keySet().forEach(info -> info.getPatternValues().forEach(pattern -> {
      String path = pattern.startsWith("/") ? pattern : "/" + pattern;
      if (!path.matches("/api/v\\d/private/.*") || path.startsWith("/api/v1/private/erp/")
          || path.equals("/api/v1/private/login")) {
        return;
      }
      String url = path.replaceAll("\\{(store|storeCode|merchant)\\}|(?<=/store/)\\{code\\}", "DEFAULT")
          .replaceAll("\\{[^/]+\\}", "999999") + "?store=DEFAULT";
      info.getMethodsCondition().getMethods().stream().filter(method -> method != RequestMethod.GET)
          .forEach(method -> {
            ResponseEntity<String> response = testRestTemplate.exchange(url, method.asHttpMethod(),
                new HttpEntity<>("{}", caller), String.class);
            if (response.getStatusCode().is2xxSuccessful()) {
              succeeded.add(method + " " + path + " -> " + response.getStatusCode().value());
            }
          });
    }));
    assertEquals(List.of(), succeeded);
  }

  @Test
  void theRoutesAVisitorCanAbuseAreRateLimited() throws Exception {
    for (String path : List.of("/api/v1/customer/register", "/api/v1/customer/password/reset/request",
        "/api/v1/user/password/reset/request", "/api/v1/store/signup", "/api/v1/contact",
        "/api/v1/leads", "/api/v1/support/tickets", "/api/v1/support/tickets/lookup")) {
      MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
      request.setContentType("application/json");
      ServletRequestPathUtils.parseAndCache(request);
      HandlerExecutionChain chain = handlers.getHandler(request);
      assertTrue(chain.getInterceptorList().stream().anyMatch(PublicWriteThrottle.class::isInstance), path);
    }
  }

  private HttpHeaders member(String role) {
    String name = role.toLowerCase().replace("admin_", "") + "@roles.test";
    if (!userExists(STORE_B, name)) {
      PersistableUser user = new PersistableUser();
      user.setUserName(name);
      user.setEmailAddress(name);
      user.setFirstName("Role");
      user.setLastName("Test");
      user.setDefaultLanguage("en");
      user.setPassword(PASSWORD);
      user.setRepeatPassword(PASSWORD);
      user.setStore(STORE_B);
      user.setActive(true);
      user.setGroups(new ArrayList<>(List.of(new PersistableGroup(role))));
      ResponseEntity<String> created = testRestTemplate.exchange("/api/v1/private/user/?store=" + STORE_B,
          HttpMethod.POST, new HttpEntity<>(user, getHeader()), String.class);
      assertEquals(200, created.getStatusCode().value(), created.getBody());
    }
    return getHeader(name, PASSWORD);
  }
}
