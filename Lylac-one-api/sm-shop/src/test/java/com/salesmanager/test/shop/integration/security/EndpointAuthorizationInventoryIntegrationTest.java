package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Every mapped handler, not a security matcher list, says what is reachable (system audit AUD-12):
 * no admin or customer route answers an anonymous caller, and a new public route that writes has
 * to be added to the list below on purpose.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class EndpointAuthorizationInventoryIntegrationTest extends ServicesTestSupport {

  private static final Pattern VARIABLE = Pattern.compile("\\{[^/]*?\\}");

  /** Sign-in and token routes, which are how a caller gets a token. */
  private static final Pattern OPEN = Pattern.compile(
      "/api/v\\d/(private|auth|customer)/(login|refresh|register)|/api/v\\d/auth/customer/(login|register)");

  /**
   * Writes a visitor may call with no account: shopping, signing up, password reset, and the
   * stock import, which checks the store's own key. The last block answers but does nothing or
   * is unfinished Shopizer code; it is listed so that it stays visible.
   */
  private static final Set<String> PUBLIC_WRITES = new TreeSet<>(Set.of(
      "POST /api/v1/cart", "PUT /api/v1/cart/{code}", "POST /api/v1/cart/{code}/multi",
      "DELETE /api/v1/cart/{code}/product/{sku}", "POST /api/v1/cart/{code}/promo/{promo}",
      "DELETE /api/v1/cart/{code}/promo",
      "POST /api/v1/cart/{code}/checkout", "POST /api/v1/cart/{code}/payment/init",
      "POST /api/v1/cart/{code}/shipping", "POST /api/v1/customers/{id}/cart",
      "POST /api/v1/customer/login", "POST /api/v1/customer/logout", "POST /api/v1/customer/register",
      "POST /api/v1/customer/password/reset/request", "POST /api/v1/customer/{store}/password/{token}",
      "POST /api/v1/user/password/reset/request", "POST /api/v1/user/{store}/password/{token}",
      "POST /api/v1/private/login",
      "POST /api/v1/search", "POST /api/v1/search/autocomplete",
      "POST /api/v2/product/{id}/variation", "PUT /api/v1/stock/{code}",
      "POST /api/v1/contact", "POST /api/v1/newsletter", "PUT /api/v1/newsletter/{email}",
      "DELETE /api/v1/newsletter/{email}", "POST /api/v1/store/signup", "DELETE /api/v1/content/folder",
      "POST /services/public/{store}/contact",
      // storefront counters with no personal field, allowed by ADR 0048 (storefront plan R6)
      "POST /api/v1/store/events",
      // a pharmacy asks for a demo: rate limited, and read only by the platform admin (ADR 0056)
      "POST /api/v1/leads",
      // a visitor sends a support ticket, and follows it with its number and phone (ADR 0056): both rate limited
      "POST /api/v1/support/tickets", "POST /api/v1/support/tickets/lookup"));

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  private RequestMappingHandlerMapping handlers;

  private record Route(RequestMethod method, String path) {}

  @Test
  void noAdminOrCustomerRouteAnswersAnAnonymousCaller() {
    List<String> open = new ArrayList<>();
    int checked = 0;
    for (Route route : routes()) {
      if (!isSecured(route.path())) {
        continue;
      }
      String url = VARIABLE.matcher(route.path()).replaceAll("1");
      HttpHeaders headers = new HttpHeaders();
      headers.set(HttpHeaders.CONTENT_TYPE, "application/json");
      headers.set(HttpHeaders.ACCEPT, "application/json");
      int status = testRestTemplate.exchange(url, HttpMethod.valueOf(route.method().name()),
          new HttpEntity<>(headers), String.class).getStatusCode().value();
      checked++;
      if (status != 401 && status != 403) {
        open.add(route.method() + " " + route.path() + " -> " + status);
      }
    }
    assertTrue(checked > 100, "only " + checked + " secured routes were found");
    assertEquals(List.of(), open);
  }

  /**
   * A browser asks with OPTIONS, and never with a token, before the admin or the storefront on its
   * own address calls a signed-in route. A refused question means the page cannot make the call at
   * all, whatever the user's roles are.
   */
  @Test
  void everySignedInApiRouteAnswersTheBrowsersPreflight() throws Exception {
    // not the rest template: its client drops the Origin and Access-Control-Request-* headers
    HttpClient browser = HttpClient.newHttpClient();
    List<String> refused = new ArrayList<>();
    int checked = 0;
    for (Route route : routes()) {
      if (!route.path().startsWith("/api/") || !isSecured(route.path())) {
        continue;
      }
      String url = VARIABLE.matcher(route.path()).replaceAll("1");
      int status = browser.send(HttpRequest.newBuilder(URI.create(testRestTemplate.getRootUri() + url))
          .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
          .header("Origin", "http://localhost:4200")
          .header("Access-Control-Request-Method", route.method().name())
          .header("Access-Control-Request-Headers", "authorization,content-type")
          .build(), HttpResponse.BodyHandlers.discarding()).statusCode();
      checked++;
      if (status != 200) {
        refused.add(route.method() + " " + route.path() + " -> " + status);
      }
    }
    assertTrue(checked > 100, "only " + checked + " signed-in routes were found");
    assertEquals(List.of(), refused);
  }

  @Test
  void everyPublicWriteIsListed() {
    Set<String> found = new TreeSet<>();
    for (Route route : routes()) {
      if (route.method() != RequestMethod.GET && !isSecured(route.path())
          && (route.path().startsWith("/api/") || route.path().startsWith("/services/"))) {
        found.add(route.method() + " " + route.path());
      }
    }
    assertEquals(PUBLIC_WRITES, found);
  }

  private static boolean isSecured(String path) {
    return (path.contains("/private/") || path.contains("/auth/")) && !OPEN.matcher(path).matches();
  }

  private List<Route> routes() {
    List<Route> routes = new ArrayList<>();
    handlers.getHandlerMethods().keySet().forEach(info -> info.getPatternValues().forEach(pattern -> {
      String path = pattern.startsWith("/") ? pattern : "/" + pattern;
      Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
      // a handler with no method answers any; GET stands for the read and POST for the write
      for (RequestMethod method : methods.isEmpty() ? Set.of(RequestMethod.GET, RequestMethod.POST) : methods) {
        routes.add(new Route(method, path));
      }
    }));
    return routes;
  }
}
