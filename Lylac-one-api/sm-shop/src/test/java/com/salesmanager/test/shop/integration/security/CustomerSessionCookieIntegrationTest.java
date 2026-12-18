package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.shop.store.security.CustomerSessionCookie;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * The customer session cookie (ADR 0024): the token stays in an httpOnly cookie, calls that
 * change data need the CSRF token, and bearer clients work as before.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class CustomerSessionCookieIntegrationTest extends ServicesTestSupport {

  private static final String STORE = "?store=" + Constants.DEFAULT_STORE;
  private static final String PROFILE = "/api/v1/auth/customer/profile" + STORE;

  /** A signed-in cookie session: the cookie's token and the CSRF token from the body. */
  private record Session(String token, String csrf) {
    HttpHeaders headers(boolean withCsrf) {
      HttpHeaders headers = new HttpHeaders();
      headers.add(HttpHeaders.COOKIE, CustomerSessionCookie.NAME + "=" + token);
      if (withCsrf) {
        headers.add(CustomerSessionCookie.CSRF_HEADER, csrf);
      }
      return headers;
    }
  }

  @Test
  void signingInPutsTheTokenInAnHttpOnlyCookie() {
    register("cookie-in@default.test", "Cookie1pass");

    ResponseEntity<AuthenticationResponse> response = login("cookie-in@default.test", "Cookie1pass", true);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    String cookie = sessionCookie(response.getHeaders());
    assertTrue(cookie.contains("HttpOnly"), cookie);
    assertTrue(cookie.contains("SameSite=Lax"), cookie);
    assertTrue(cookie.contains("Path=/api"), cookie);
    assertTrue(cookie.contains("Secure"), cookie);
    assertTrue(cookie.contains("Max-Age="), cookie);
    assertNull(response.getBody().getToken(), "the token must not reach the page");
    assertEquals(CustomerSessionCookie.csrfFor(cookieValue(cookie)), response.getBody().getCsrfToken());
    assertTrue(response.getBody().getExpires() > System.currentTimeMillis());

    Session session = new Session(cookieValue(cookie), response.getBody().getCsrfToken());
    ResponseEntity<String> profile = testRestTemplate.exchange(PROFILE, HttpMethod.GET,
        new HttpEntity<>(session.headers(false)), String.class);
    assertEquals(HttpStatus.OK, profile.getStatusCode());
    assertTrue(profile.getBody().contains("cookie-in@default.test"), profile.getBody());
  }

  @Test
  void aChangeNeedsTheCsrfToken() {
    register("cookie-csrf@default.test", "Cookie1pass");
    Session session = signIn("cookie-csrf@default.test", "Cookie1pass");
    PersistableCustomer update = customer("cookie-csrf@default.test", null);
    update.getBilling().setFirstName("Renamed");

    assertEquals(HttpStatus.FORBIDDEN, patchProfile(update, session.headers(false)).getStatusCode());
    HttpHeaders wrong = session.headers(false);
    wrong.add(CustomerSessionCookie.CSRF_HEADER, CustomerSessionCookie.csrfFor("another token"));
    assertEquals(HttpStatus.FORBIDDEN, patchProfile(update, wrong).getStatusCode());

    ResponseEntity<String> saved = patchProfile(update, session.headers(true));
    assertEquals(HttpStatus.OK, saved.getStatusCode(), saved.getBody());
  }

  @Test
  void refreshRenewsTheCookie() {
    register("cookie-refresh@default.test", "Cookie1pass");
    Session session = signIn("cookie-refresh@default.test", "Cookie1pass");

    HttpHeaders headers = session.headers(false);
    headers.add(CustomerSessionCookie.MODE_HEADER, "cookie");
    ResponseEntity<AuthenticationResponse> refreshed = testRestTemplate.exchange(
        "/api/v1/auth/customer/refresh" + STORE, HttpMethod.GET, new HttpEntity<>(headers),
        AuthenticationResponse.class);

    assertEquals(HttpStatus.OK, refreshed.getStatusCode());
    String token = cookieValue(sessionCookie(refreshed.getHeaders()));
    assertNull(refreshed.getBody().getToken());
    assertEquals(CustomerSessionCookie.csrfFor(token), refreshed.getBody().getCsrfToken());
  }

  @Test
  void signingOutRemovesTheCookie() {
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/logout" + STORE,
        new HttpEntity<>(new HttpHeaders()), String.class);

    assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
    String cookie = sessionCookie(response.getHeaders());
    assertTrue(cookie.startsWith(CustomerSessionCookie.NAME + "=;"), cookie);
    assertTrue(cookie.contains("Max-Age=0"), cookie);
  }

  @Test
  void aBearerClientStillGetsTheToken() {
    register("cookie-bearer@default.test", "Cookie1pass");

    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/login" + STORE,
        new HttpEntity<>(new AuthenticationRequest("cookie-bearer@default.test", "Cookie1pass")), String.class);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertTrue(response.getBody().contains("\"token\":\"ey"), response.getBody());
    assertFalse(response.getBody().contains("csrfToken"), response.getBody());
    assertNull(response.getHeaders().get(HttpHeaders.SET_COOKIE));
  }

  @Test
  void theCookieOpensNoAdminRoute() {
    register("cookie-admin@default.test", "Cookie1pass");
    Session session = signIn("cookie-admin@default.test", "Cookie1pass");

    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/profile",
        HttpMethod.GET, new HttpEntity<>(session.headers(true)), String.class);

    assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
  }

  private ResponseEntity<String> patchProfile(PersistableCustomer update, HttpHeaders headers) {
    return testRestTemplate.exchange("/api/v1/auth/customer/" + STORE, HttpMethod.PATCH,
        new HttpEntity<>(update, headers), String.class);
  }

  private Session signIn(String email, String password) {
    ResponseEntity<AuthenticationResponse> response = login(email, password, true);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    return new Session(cookieValue(sessionCookie(response.getHeaders())), response.getBody().getCsrfToken());
  }

  private ResponseEntity<AuthenticationResponse> login(String email, String password, boolean cookie) {
    HttpHeaders headers = new HttpHeaders();
    if (cookie) {
      headers.add(CustomerSessionCookie.MODE_HEADER, "cookie");
    }
    return testRestTemplate.postForEntity("/api/v1/customer/login" + STORE,
        new HttpEntity<>(new AuthenticationRequest(email, password), headers), AuthenticationResponse.class);
  }

  private static String sessionCookie(HttpHeaders headers) {
    List<String> cookies = headers.get(HttpHeaders.SET_COOKIE);
    assertNotNull(cookies, "no Set-Cookie header");
    return cookies.stream().filter(c -> c.startsWith(CustomerSessionCookie.NAME + "=")).findFirst()
        .orElseThrow(() -> new AssertionError("no session cookie in " + cookies));
  }

  private static String cookieValue(String setCookie) {
    String value = setCookie.substring(CustomerSessionCookie.NAME.length() + 1);
    return value.substring(0, value.indexOf(';'));
  }

  private PersistableCustomer customer(String email, String password) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setPassword(password);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Cookie");
    billing.setLastName("Holder");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(Constants.DEFAULT_STORE);
    return customer;
  }

  private void register(String email, String password) {
    if (login(email, password, false).getStatusCode() == HttpStatus.OK) {
      return;
    }
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register" + STORE,
        new HttpEntity<>(customer(email, password), getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }
}
