package com.salesmanager.test.shop.integration.product;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Arrays;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.product.relationship.ProductRelationshipService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.product.ProductSpecification;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.shop.model.entity.Entity;
import com.salesmanager.shop.model.references.PersistableAddress;
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.shop.model.store.PersistableMerchantStore;
import com.salesmanager.shop.model.user.PersistableUser;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Deleting a product group is an admin write: it needs an admin token and only reaches the store the
 * caller belongs to. The old public route DELETE /api/v1/products/group/{code} must no longer delete.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class ProductGroupDeleteAuthorizationIntegrationTest extends ServicesTestSupport {

	private static final String STORE_A = "DEFAULT";
	private static final String STORE_B = "GRPDEL_B";
	private static final String PASSWORD = "Password1";
	private static final String ADMIN_A = "grpdel.a@test.com";
	private static final String ADMIN_B = "grpdel.b@test.com";

	private static final String PRIVATE_DELETE = "/api/v1/private/products/group/%s?store=%s";
	private static final String LEGACY_PUBLIC_DELETE = "/api/v1/products/group/%s?store=%s";

	@Autowired
	private MerchantStoreService merchantStoreService;
	@Autowired
	private ProductRelationshipService productRelationshipService;

	@BeforeAll
	public void createSecondStoreAndAdmins() {
		HttpHeaders superadmin = getHeader();

		PersistableAddress address = new PersistableAddress();
		address.setAddress("121212 simple address");
		address.setPostalCode("12345");
		address.setCountry("US");
		address.setCity("FT LD");
		address.setStateProvince("FL");

		PersistableMerchantStore store = new PersistableMerchantStore();
		store.setCode(STORE_B);
		store.setName(STORE_B);
		store.setCurrency("CAD");
		store.setDefaultLanguage("en");
		store.setEmail("grpdel@test.com");
		store.setPhone("444-555-6666");
		store.setSupportedLanguages(Arrays.asList("en"));
		store.setAddress(address);
		assertEquals(HttpStatus.OK, testRestTemplate.exchange("/api/v1/private/store/", HttpMethod.POST,
				new HttpEntity<>(store, superadmin), Void.class).getStatusCode());

		// manufacturers are per store: products need the default one in store B as well
		ResponseEntity<String> manufacturer = testRestTemplate.exchange("/api/v1/private/manufacturer?store=" + STORE_B,
				HttpMethod.POST, new HttpEntity<>(manufacturer(Manufacturer.DEFAULT_MANUFACTURER), superadmin), String.class);
		assertTrue(manufacturer.getStatusCode().is2xxSuccessful(), manufacturer.toString());

		createAdmin(ADMIN_A, STORE_A, superadmin);
		createAdmin(ADMIN_B, STORE_B, superadmin);
	}

	private void createAdmin(String userName, String storeCode, HttpHeaders superadmin) {
		PersistableUser user = new PersistableUser();
		user.setDefaultLanguage("en");
		user.setEmailAddress(userName);
		user.setUserName(userName);
		user.setFirstName("Group");
		user.setLastName("Admin");
		user.setPassword(PASSWORD);
		user.setActive(true);
		user.setRepeatPassword(PASSWORD);
		PersistableGroup group = new PersistableGroup();
		group.setName("ADMIN");
		user.getGroups().add(group);
		ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/?store=" + storeCode,
				HttpMethod.POST, new HttpEntity<>(user, superadmin), String.class);
		assertEquals(HttpStatus.OK, response.getStatusCode(), response.toString());
	}

	/**
	 * A group is only visible to the store-scoped lookup the delete uses once a product is in it, so the
	 * group gets one product of the given store.
	 */
	private void createGroup(String code, String storeCode, HttpHeaders headers) {
		PersistableProduct newProduct = product(code + "_" + storeCode);
		ProductSpecification specifications = new ProductSpecification();
		specifications.setManufacturer(Manufacturer.DEFAULT_MANUFACTURER);
		newProduct.setProductSpecifications(specifications);
		newProduct.setPrice(BigDecimal.TEN);
		ResponseEntity<Entity> product = testRestTemplate.exchange("/api/v2/private/product?store=" + storeCode,
				HttpMethod.POST, new HttpEntity<>(newProduct, headers), Entity.class);
		assertEquals(HttpStatus.CREATED, product.getStatusCode(), product.toString());
		ResponseEntity<String> added = testRestTemplate.exchange(
				"/api/v1/private/products/" + product.getBody().getId() + "/group/" + code + "?store=" + storeCode,
				HttpMethod.POST, new HttpEntity<>(headers), String.class);
		assertEquals(HttpStatus.CREATED, added.getStatusCode(), added.toString());
	}

	/**
	 * Reads through the same store-scoped query the delete uses. GET /private/product/groups is not
	 * used: its query (product = null) matches no rows on Hibernate 7.
	 */
	private boolean hasGroup(String code, String storeCode) {
		try {
			MerchantStore store = merchantStoreService.getByCode(storeCode);
			return !productRelationshipService.getByGroup(store, code).isEmpty();
		} catch (ServiceException e) {
			throw new IllegalStateException(e);
		}
	}

	@Test
	public void unauthenticatedDeleteIsRejectedAndKeepsTheGroup() {
		createGroup("ANON_GROUP", STORE_A, getHeader());

		ResponseEntity<String> response = testRestTemplate.exchange(String.format(PRIVATE_DELETE, "ANON_GROUP", STORE_A),
				HttpMethod.DELETE, HttpEntity.EMPTY, String.class);

		assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
		assertTrue(hasGroup("ANON_GROUP", STORE_A));
	}

	@Test
	public void legacyPublicRouteNoLongerDeletes() {
		createGroup("LEGACY_GROUP", STORE_A, getHeader());

		ResponseEntity<String> anonymous = testRestTemplate.exchange(String.format(LEGACY_PUBLIC_DELETE, "LEGACY_GROUP", STORE_A),
				HttpMethod.DELETE, HttpEntity.EMPTY, String.class);
		ResponseEntity<String> admin = testRestTemplate.exchange(String.format(LEGACY_PUBLIC_DELETE, "LEGACY_GROUP", STORE_A),
				HttpMethod.DELETE, new HttpEntity<>(getHeader(ADMIN_A, PASSWORD)), String.class);

		assertFalse(anonymous.getStatusCode().is2xxSuccessful(), anonymous.toString());
		assertFalse(admin.getStatusCode().is2xxSuccessful(), admin.toString());
		assertTrue(hasGroup("LEGACY_GROUP", STORE_A));
	}

	@Test
	public void storeAdminDeletesOnlyInOwnStore() {
		// the same group code exists in both stores
		createGroup("SHARED_CODE", STORE_A, getHeader());
		createGroup("SHARED_CODE", STORE_B, getHeader());

		// admin of store B cannot delete in store A
		ResponseEntity<String> crossStore = testRestTemplate.exchange(String.format(PRIVATE_DELETE, "SHARED_CODE", STORE_A),
				HttpMethod.DELETE, new HttpEntity<>(getHeader(ADMIN_B, PASSWORD)), String.class);
		assertTrue(crossStore.getStatusCode().is4xxClientError(), crossStore.toString());
		assertTrue(hasGroup("SHARED_CODE", STORE_A));
		assertTrue(hasGroup("SHARED_CODE", STORE_B));

		// admin of store A deletes in store A, and store B is untouched
		ResponseEntity<String> own = testRestTemplate.exchange(String.format(PRIVATE_DELETE, "SHARED_CODE", STORE_A),
				HttpMethod.DELETE, new HttpEntity<>(getHeader(ADMIN_A, PASSWORD)), String.class);
		assertEquals(HttpStatus.OK, own.getStatusCode(), own.toString());
		assertFalse(hasGroup("SHARED_CODE", STORE_A));
		assertTrue(hasGroup("SHARED_CODE", STORE_B));

		// admin of store B deletes in store B
		ResponseEntity<String> ownB = testRestTemplate.exchange(String.format(PRIVATE_DELETE, "SHARED_CODE", STORE_B),
				HttpMethod.DELETE, new HttpEntity<>(getHeader(ADMIN_B, PASSWORD)), String.class);
		assertEquals(HttpStatus.OK, ownB.getStatusCode(), ownB.toString());
		assertFalse(hasGroup("SHARED_CODE", STORE_B));
	}
}
