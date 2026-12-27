package com.salesmanager.test.shop.integration.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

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
import com.salesmanager.shop.model.store.ReadableMerchantStore;
import com.salesmanager.shop.model.store.ReadableMerchantStoreList;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Plan module 2.8: GET /api/v1/nearbyStore takes the customer's latitude and longitude as named
 * and lists stores within 10 km, nearest first. The query used to read its parameters the other
 * way round, which only worked because the storefront swapped them too.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class NearbyStoresIntegrationTest extends ServicesTestSupport {

  // Koramangala, about 5 km from MG Road; Mumbai is far outside the radius.
  private static final String NEAR = "nearkoramangala";
  private static final String MG_ROAD = "nearmgroad";
  private static final String FAR = "nearmumbai";

  private void storeAt(String code, String latitude, String longitude) {
    if (!storeExists(code)) {
      createStore(code);
    }
    PersistableAddress address = new PersistableAddress();
    address.setAddress("1 Test Road");
    address.setPostalCode("560001");
    address.setCountry("IN");
    address.setCity("Bengaluru");
    address.setStateProvince("KA");

    PersistableMerchantStore store = new PersistableMerchantStore();
    store.setCode(code);
    store.setName("Test pharmacy " + code);
    store.setCurrency("INR");
    store.setDefaultLanguage("en");
    store.setSupportedLanguages(Arrays.asList("en"));
    store.setEmail(code + "@pharmacy.test");
    store.setPhone("9000000000");
    store.setAddress(address);
    PersistableStoreProfile profile = new PersistableStoreProfile();
    profile.setLatitude(new BigDecimal(latitude));
    profile.setLongitude(new BigDecimal(longitude));
    store.setProfile(profile);

    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/store/" + code,
        HttpMethod.PUT, new HttpEntity<>(store, getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private List<String> nearby(String latitude, String longitude) {
    ResponseEntity<ReadableMerchantStoreList> response = testRestTemplate.getForEntity(
        "/api/v1/nearbyStore?latitude=" + latitude + "&longitude=" + longitude,
        ReadableMerchantStoreList.class);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    return response.getBody().getData().stream().map(ReadableMerchantStore::getCode)
        .collect(Collectors.toList());
  }

  @Test
  public void listsStoresNearTheGivenLatitudeAndLongitudeNearestFirst() {
    storeAt(NEAR, "12.9352000", "77.6245000");
    storeAt(MG_ROAD, "12.9756000", "77.6066000");
    storeAt(FAR, "19.0760000", "72.8777000");

    List<String> codes = nearby("12.9350", "77.6240");

    assertTrue(codes.contains(NEAR), codes.toString());
    assertTrue(codes.contains(MG_ROAD), codes.toString());
    assertFalse(codes.contains(FAR), codes.toString());
    assertTrue(codes.indexOf(NEAR) < codes.indexOf(MG_ROAD), codes.toString());

    // From Mumbai, only the Mumbai store is near.
    List<String> fromMumbai = nearby("19.0760", "72.8777");
    assertTrue(fromMumbai.contains(FAR), fromMumbai.toString());
    assertFalse(fromMumbai.contains(NEAR), fromMumbai.toString());
  }

  @Test
  public void swappedCoordinatesFindNothingInBengaluru() {
    storeAt(NEAR, "12.9352000", "77.6245000");
    // latitude 77.6, longitude 12.9 is in the Arctic Ocean
    List<String> codes = nearby("77.6240", "12.9350");
    assertFalse(codes.contains(NEAR), codes.toString());
  }

  @Test
  public void missingOrOutOfRangeLocationIsAClientError() {
    ResponseEntity<String> missing = testRestTemplate.getForEntity("/api/v1/nearbyStore", String.class);
    assertEquals(HttpStatus.BAD_REQUEST, missing.getStatusCode());
    ResponseEntity<String> outOfRange = testRestTemplate.getForEntity(
        "/api/v1/nearbyStore?latitude=120&longitude=77.6", String.class);
    assertEquals(HttpStatus.BAD_REQUEST, outOfRange.getStatusCode());
  }

  @Test
  public void pagesFiltersAndSortsWhenAsked() {
    storeAt(NEAR, "12.9352000", "77.6245000");
    storeAt(MG_ROAD, "12.9756000", "77.6066000");

    ResponseEntity<ReadableMerchantStoreList> first = testRestTemplate.getForEntity(
        "/api/v1/nearbyStore?latitude=12.9350&longitude=77.6240&q=Test+pharmacy+near&count=1&page=0",
        ReadableMerchantStoreList.class);
    assertEquals(HttpStatus.OK, first.getStatusCode());
    assertEquals(1, first.getBody().getData().size());
    assertEquals(NEAR, first.getBody().getData().get(0).getCode());
    assertTrue(first.getBody().getRecordsTotal() >= 2, String.valueOf(first.getBody().getRecordsTotal()));
    assertEquals(first.getBody().getRecordsTotal(), first.getBody().getTotalPages());

    // by name, "nearkoramangala" comes before "nearmgroad" whatever the distance
    ResponseEntity<ReadableMerchantStoreList> byName = testRestTemplate.getForEntity(
        "/api/v1/nearbyStore?latitude=12.9756&longitude=77.6066&q=Test+pharmacy+near&sort=name&count=50",
        ReadableMerchantStoreList.class);
    List<String> codes = byName.getBody().getData().stream().map(ReadableMerchantStore::getCode)
        .collect(Collectors.toList());
    assertTrue(codes.indexOf(NEAR) < codes.indexOf(MG_ROAD), codes.toString());

    ResponseEntity<String> badSort = testRestTemplate.getForEntity(
        "/api/v1/nearbyStore?latitude=12.9350&longitude=77.6240&sort=rating", String.class);
    assertEquals(HttpStatus.BAD_REQUEST, badSort.getStatusCode());
  }
}
