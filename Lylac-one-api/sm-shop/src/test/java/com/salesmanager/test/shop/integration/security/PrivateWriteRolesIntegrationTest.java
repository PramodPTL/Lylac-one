package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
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
        // the origin and package handlers are stricter than the rule and leave ADMIN_STORE out
        if (role.equals("ADMIN_STORE") && !path.startsWith("/api/v1/private/shipping/")) {
          assertTrue(status != 401 && status != 403, role + " " + path + " -> " + status);
        } else if (role.equals("ADMIN_STORE")) {
          assertEquals(401, status, role + " " + path);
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
