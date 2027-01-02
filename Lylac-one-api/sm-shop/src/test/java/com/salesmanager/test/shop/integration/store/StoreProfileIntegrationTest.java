package com.salesmanager.test.shop.integration.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.references.PersistableAddress;
import com.salesmanager.shop.model.store.PersistableMerchantStore;
import com.salesmanager.shop.model.store.PersistableStoreProfile;
import com.salesmanager.shop.model.store.ReadableMerchantStoreDetails;
import com.salesmanager.shop.model.store.ReadableStoreProfile;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Plan module 2.7: a store's own profile (description, images, contact, location, licences)
 * is saved through the admin store update and comes back on the public details endpoint
 * the storefront reads. verified, featured and status stay platform-owned.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class StoreProfileIntegrationTest extends ServicesTestSupport {

  private static final String CODE = "profilestore";

  private PersistableMerchantStore storeBody() {
    PersistableAddress address = new PersistableAddress();
    address.setAddress("1 Test Road");
    address.setPostalCode("560001");
    address.setCountry("IN");
    address.setCity("Bengaluru");
    address.setStateProvince("KA");

    PersistableMerchantStore store = new PersistableMerchantStore();
    store.setCode(CODE);
    store.setName("Profile pharmacy");
    store.setCurrency("INR");
    store.setDefaultLanguage("en");
    store.setSupportedLanguages(Arrays.asList("en"));
    store.setEmail(CODE + "@pharmacy.test");
    store.setPhone("9000000000");
    store.setAddress(address);
    return store;
  }

  private void ensureStore() {
    if (!storeExists(CODE)) {
      createStore(CODE);
    }
  }

  private ResponseEntity<Void> update(PersistableMerchantStore body) {
    return testRestTemplate.exchange("/api/v1/private/store/" + CODE, HttpMethod.PUT,
        new HttpEntity<>(body, getHeader()), Void.class);
  }

  private ReadableStoreProfile publicProfile() {
    ResponseEntity<ReadableMerchantStoreDetails> response = testRestTemplate.getForEntity(
        "/api/v1/merchant/store/" + CODE + "/details", ReadableMerchantStoreDetails.class);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    return response.getBody().getProfile();
  }

  @Test
  public void savedProfileIsReturnedOnPublicDetails() {
    ensureStore();
    PersistableStoreProfile profile = new PersistableStoreProfile();
    profile.setDescription("Family pharmacy since 1998.");
    profile.setShortDescription("Open late, home delivery.");
    profile.setCoverImageUrl("https://cdn.example.test/cover.jpg");
    profile.setWhatsappNumber("919000000001");
    profile.setSupportEmail("help@profile.test");
    profile.setPharmacyLicenseNumber("KA-RX-1234");
    profile.setDrugLicenseNumber("DL-5678");
    profile.setFssaiNumber(" 12345678901234 ");
    profile.setGstNumber("29ABCDE1234F1Z5");
    profile.setLicenseExpiryDate("2030-03-31");
    profile.setLatitude(new BigDecimal("12.9716000"));
    profile.setLongitude(new BigDecimal("77.5946000"));
    profile.setAcceptingOrders(Boolean.FALSE);

    PersistableMerchantStore body = storeBody();
    body.setProfile(profile);
    assertEquals(HttpStatus.OK, update(body).getStatusCode());

    ReadableStoreProfile saved = publicProfile();
    assertNotNull(saved);
    assertEquals("Family pharmacy since 1998.", saved.getDescription());
    assertEquals("Open late, home delivery.", saved.getShortDescription());
    assertEquals("https://cdn.example.test/cover.jpg", saved.getCoverImageUrl());
    assertEquals("919000000001", saved.getWhatsappNumber());
    assertEquals("help@profile.test", saved.getSupportEmail());
    assertEquals("KA-RX-1234", saved.getPharmacyLicenseNumber());
    assertEquals("DL-5678", saved.getDrugLicenseNumber());
    assertEquals("12345678901234", saved.getFssaiNumber());
    assertEquals("29ABCDE1234F1Z5", saved.getGstNumber());
    assertEquals("2030-03-31", saved.getLicenseExpiryDate());
    assertEquals(0, new BigDecimal("12.9716").compareTo(saved.getLatitude()));
    assertEquals(0, new BigDecimal("77.5946").compareTo(saved.getLongitude()));
    assertFalse(saved.getAcceptingOrders());
    assertFalse(Boolean.TRUE.equals(saved.getVerified()));
  }

  @Test
  public void anFssaiNumberHas14DigitsAndCanBeCleared() {
    ensureStore();
    PersistableStoreProfile profile = new PersistableStoreProfile();
    profile.setFssaiNumber("12345678901234");
    PersistableMerchantStore body = storeBody();
    body.setProfile(profile);
    assertEquals(HttpStatus.OK, update(body).getStatusCode());

    profile.setFssaiNumber("1234");
    assertFalse(update(body).getStatusCode().is2xxSuccessful());
    assertEquals("12345678901234", publicProfile().getFssaiNumber());

    profile.setFssaiNumber("");
    assertEquals(HttpStatus.OK, update(body).getStatusCode());
    org.junit.jupiter.api.Assertions.assertNull(publicProfile().getFssaiNumber());
  }

  @Test
  public void updateWithoutProfileKeepsTheSavedProfile() {
    ensureStore();
    PersistableStoreProfile profile = new PersistableStoreProfile();
    profile.setDescription("Kept description");
    PersistableMerchantStore withProfile = storeBody();
    withProfile.setProfile(profile);
    assertEquals(HttpStatus.OK, update(withProfile).getStatusCode());
    assertEquals("Kept description", publicProfile().getDescription(), "after first update");

    assertEquals(HttpStatus.OK, update(storeBody()).getStatusCode());

    assertEquals("Kept description", publicProfile().getDescription());
  }

  @Test
  public void storeCannotMarkItselfVerified() {
    ensureStore();
    String json = "{\"code\":\"" + CODE + "\",\"name\":\"Profile pharmacy\",\"currency\":\"INR\","
        + "\"defaultLanguage\":\"en\",\"supportedLanguages\":[\"en\"],\"email\":\"" + CODE + "@pharmacy.test\","
        + "\"phone\":\"9000000000\",\"address\":{\"address\":\"1 Test Road\",\"postalCode\":\"560001\","
        + "\"country\":\"IN\",\"city\":\"Bengaluru\",\"stateProvince\":\"KA\"},"
        + "\"profile\":{\"verified\":true,\"featured\":true,\"status\":\"ACTIVE\"}}";
    org.springframework.http.HttpHeaders headers = getHeader();
    testRestTemplate.exchange("/api/v1/private/store/" + CODE, HttpMethod.PUT, new HttpEntity<>(json, headers), String.class);

    ReadableStoreProfile saved = publicProfile();
    assertFalse(Boolean.TRUE.equals(saved.getVerified()));
    assertFalse(Boolean.TRUE.equals(saved.getFeatured()));
  }

  @Test
  public void badLicenceDateIsAClientError() {
    ensureStore();
    PersistableStoreProfile profile = new PersistableStoreProfile();
    profile.setLicenseExpiryDate("31/03/2030");
    PersistableMerchantStore body = storeBody();
    body.setProfile(profile);
    ResponseEntity<Void> response = update(body);
    assertTrue(response.getStatusCode().is4xxClientError(), "got " + response.getStatusCode());
  }
}
