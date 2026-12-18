package com.salesmanager.test.shop.integration.store;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.references.PersistableAddress;
import com.salesmanager.shop.model.store.PersistableMerchantStore;
import com.salesmanager.shop.model.store.ReadableMerchantStore;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * A store's web address name: made from the code when not given, checked, unique, and
 * resolved by a public lookup (plan module 4.1, ADR 0006, ADR 0009).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class StoreSlugIntegrationTest extends ServicesTestSupport {

  @Test
  void theDefaultStoreAndAStoreMadeWithoutASlugCanBeFoundByOne() {
    ensureStoreB();

    assertEquals(STORE_A, lookup("default").getBody().getCode());
    ResponseEntity<ReadableMerchantStore> storeB = lookup("StoreB");
    assertEquals(HttpStatus.OK, storeB.getStatusCode());
    assertEquals(STORE_B, storeB.getBody().getCode());
    assertEquals("storeb", storeB.getBody().getProfile().getSlug());
  }

  @Test
  void anUnknownSlugIsNotFound() {
    assertEquals(HttpStatus.NOT_FOUND,
        testRestTemplate.getForEntity("/api/v1/store/slug/no-such-pharmacy", String.class).getStatusCode());
  }

  @Test
  void aStoreCanBeCreatedWithItsOwnSlug() {
    ResponseEntity<String> created = create("SLUGOWN", "  Rajaram-Medical ");
    assertEquals(HttpStatus.OK, created.getStatusCode(), created.getBody());

    assertEquals("SLUGOWN", lookup("rajaram-medical").getBody().getCode());
  }

  @Test
  void aSlugThatBreaksTheRulesIsRefused() {
    assertEquals(HttpStatus.BAD_REQUEST, create("SLUGBAD1", "cart").getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, create("SLUGBAD2", "raja ram").getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, create("SLUGBAD3", "x").getStatusCode());
  }

  @Test
  void aSlugAnotherStoreHasIsAConflict() {
    assertEquals(HttpStatus.OK, create("SLUGFIRST", "city-pharmacy").getStatusCode());
    assertEquals(HttpStatus.CONFLICT, create("SLUGSECOND", "City-Pharmacy").getStatusCode());
  }

  @Test
  void onlyAPlatformAdminChangesASlug() {
    HttpHeaders storeBAdmin = storeBAdminHeader();

    ResponseEntity<String> byStoreAdmin = update(STORE_B, "store-b-renamed", storeBAdmin);
    assertEquals(HttpStatus.FORBIDDEN, byStoreAdmin.getStatusCode(), byStoreAdmin.getBody());

    ResponseEntity<String> sameSlug = update(STORE_B, "storeb", storeBAdmin);
    assertEquals(HttpStatus.OK, sameSlug.getStatusCode(), sameSlug.getBody());

    ResponseEntity<String> taken = update(STORE_B, "default", getHeader());
    assertEquals(HttpStatus.CONFLICT, taken.getStatusCode(), taken.getBody());

    ResponseEntity<String> byPlatformAdmin = update(STORE_B, "store-b-renamed", getHeader());
    assertEquals(HttpStatus.OK, byPlatformAdmin.getStatusCode(), byPlatformAdmin.getBody());
    assertEquals(STORE_B, lookup("store-b-renamed").getBody().getCode());

    // Put it back: other tests look store B up by the slug made from its code.
    assertEquals(HttpStatus.OK, update(STORE_B, "storeb", getHeader()).getStatusCode());
  }

  private ResponseEntity<ReadableMerchantStore> lookup(String slug) {
    return testRestTemplate.getForEntity("/api/v1/store/slug/" + slug, ReadableMerchantStore.class);
  }

  private ResponseEntity<String> create(String code, String slug) {
    PersistableMerchantStore store = store(code);
    store.setSlug(slug);
    return testRestTemplate.exchange("/api/v1/private/store/", HttpMethod.POST,
        new HttpEntity<>(store, getHeader()), String.class);
  }

  private ResponseEntity<String> update(String code, String slug, HttpHeaders headers) {
    PersistableMerchantStore store = store(code);
    store.setSlug(slug);
    return testRestTemplate.exchange("/api/v1/private/store/" + code, HttpMethod.PUT,
        new HttpEntity<>(store, headers), String.class);
  }

  private static PersistableMerchantStore store(String code) {
    PersistableAddress address = new PersistableAddress();
    address.setAddress("2 Slug Road");
    address.setPostalCode("560001");
    address.setCountry("IN");
    address.setCity("Bengaluru");
    address.setStateProvince("KA");

    PersistableMerchantStore store = new PersistableMerchantStore();
    store.setCode(code);
    store.setName("Pharmacy " + code);
    store.setCurrency("INR");
    store.setDefaultLanguage("en");
    store.setSupportedLanguages(Arrays.asList("en"));
    store.setEmail(code.toLowerCase() + "@pharmacy.test");
    store.setPhone("9000000000");
    store.setAddress(address);
    return store;
  }
}
