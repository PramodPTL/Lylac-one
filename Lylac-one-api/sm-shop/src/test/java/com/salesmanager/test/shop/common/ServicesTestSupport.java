package com.salesmanager.test.shop.common;

import static org.hamcrest.core.Is.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.OK;

import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.category.Category;
import com.salesmanager.shop.model.catalog.category.CategoryDescription;
import com.salesmanager.shop.model.catalog.category.PersistableCategory;
import com.salesmanager.shop.model.catalog.manufacturer.ManufacturerDescription;
import com.salesmanager.shop.model.catalog.manufacturer.PersistableManufacturer;
import com.salesmanager.shop.model.catalog.product.PersistableProductPrice;
import com.salesmanager.shop.model.catalog.product.ProductDescription;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.shop.model.catalog.product.product.PersistableProductInventory;
import com.salesmanager.shop.model.catalog.product.product.ProductSpecification;
import com.salesmanager.shop.model.entity.Entity;
import com.salesmanager.shop.model.shoppingcart.PersistableShoppingCartItem;
import com.salesmanager.shop.model.shoppingcart.ReadableShoppingCart;
import com.salesmanager.shop.model.store.ReadableMerchantStore;
import com.salesmanager.shop.populator.customer.ReadableCustomerList;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.shop.model.entity.EntityExists;
import com.salesmanager.shop.model.entity.UniqueEntity;
import com.salesmanager.shop.model.references.PersistableAddress;
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.shop.model.store.PersistableMerchantStore;
import com.salesmanager.shop.model.user.PersistableUser;

@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ExtendWith(SpringExtension.class)
public class ServicesTestSupport {

	@Autowired
	protected TestRestTemplate testRestTemplate;

	protected HttpHeaders getHeader() {
		return getHeader("admin@lylac-one.com", "password");
	}

	protected HttpHeaders getHeader(final String userName, final String password) {
		final ResponseEntity<AuthenticationResponse> response = testRestTemplate.postForEntity("/api/v1/private/login",
				new HttpEntity<>(new AuthenticationRequest(userName, password)), AuthenticationResponse.class);
		final HttpHeaders headers = new HttpHeaders();
		headers.setContentType(new MediaType("application", "json", Charset.forName("UTF-8")));
		headers.add("Authorization", "Bearer " + response.getBody().getToken());
		return headers;
	}

	public ReadableMerchantStore fetchStore() {
		final HttpEntity<String> httpEntity = new HttpEntity<>(getHeader());
		return testRestTemplate.exchange(String.format("/api/v1/store/%s", Constants.DEFAULT_STORE), HttpMethod.GET,
				httpEntity, ReadableMerchantStore.class).getBody();

	}

	public ReadableCustomerList fetchCustomers() {
		final HttpEntity<String> httpEntity = new HttpEntity<>(getHeader());
		return testRestTemplate
				.exchange("/api/v1/private/customers", HttpMethod.GET, httpEntity, ReadableCustomerList.class)
				.getBody();

	}

	protected PersistableManufacturer manufacturer(String code) {

		PersistableManufacturer m = new PersistableManufacturer();
		m.setCode(code);
		m.setOrder(0);

		ManufacturerDescription desc = new ManufacturerDescription();
		desc.setLanguage("en");
		desc.setName(code);

		m.getDescriptions().add(desc);

		return m;

	}

	protected PersistableCategory category(String code) {

		PersistableCategory newCategory = new PersistableCategory();
		newCategory.setCode(code);
		newCategory.setSortOrder(1);
		newCategory.setVisible(true);
		newCategory.setDepth(1);

		CategoryDescription description = new CategoryDescription();
		description.setLanguage("en");
		description.setName(code);

		List<CategoryDescription> descriptions = new ArrayList<>();
		descriptions.add(description);

		newCategory.setDescriptions(descriptions);

		return newCategory;

	}
	
	protected PersistableCategory category(String code, String name) {

		PersistableCategory newCategory = category(code);


		CategoryDescription description = new CategoryDescription();
		description.setLanguage("en");
		description.setName(name);
		description.setFriendlyUrl(name);

		List<CategoryDescription> descriptions = new ArrayList<>();
		descriptions.add(description);

		newCategory.setDescriptions(descriptions);

		return newCategory;

	}

	protected PersistableProduct product(String code) {

		PersistableProduct product = new PersistableProduct();
		// The v2 product API reads the SKU at the top level; the inventory SKU is for v1 (QA-BUG-002).
		product.setSku(code);

		PersistableProductInventory inventory = new PersistableProductInventory();
		inventory.setQuantity(5);
		inventory.setSku(code);

		final PersistableProductPrice productPrice = new PersistableProductPrice();
		productPrice.setDefaultPrice(true);

		productPrice.setPrice(new BigDecimal(250));
		productPrice.setDiscountedPrice(new BigDecimal(125));

		final List<PersistableProductPrice> productPriceList = new ArrayList<>();
		productPriceList.add(productPrice);

		inventory.setPrice(productPrice);
		product.setInventory(inventory);


		ProductDescription description = new ProductDescription();
		description.setName(code);
		description.setLanguage("en");

		product.getDescriptions().add(description);

		return product;

	}

	protected ReadableProduct sampleProduct(String code) {

		final PersistableCategory newCategory = new PersistableCategory();
		newCategory.setCode(code);
		newCategory.setSortOrder(1);
		newCategory.setVisible(true);
		newCategory.setDepth(4);

		final Category parent = new Category();

		newCategory.setParent(parent);

		final CategoryDescription description = new CategoryDescription();
		description.setLanguage("en");
		description.setName("test-cat");
		description.setFriendlyUrl("test-cat");
		description.setTitle("test-cat");

		final List<CategoryDescription> descriptions = new ArrayList<>();
		descriptions.add(description);

		newCategory.setDescriptions(descriptions);

		final HttpEntity<PersistableCategory> categoryEntity = new HttpEntity<>(newCategory, getHeader());

		final ResponseEntity<PersistableCategory> categoryResponse = testRestTemplate.postForEntity(
				"/api/v1/private/category?store=" + Constants.DEFAULT_STORE, categoryEntity, PersistableCategory.class);
		final PersistableCategory cat = categoryResponse.getBody();
		assertThat(categoryResponse.getStatusCode(), is(CREATED));
		assertNotNull(cat.getId());

		final PersistableProduct product = this.product(code);
		final ArrayList<Category> categories = new ArrayList<>();
		categories.add(cat);
		product.setCategories(categories);
		ProductSpecification specifications = new ProductSpecification();
		specifications.setManufacturer(
				com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer.DEFAULT_MANUFACTURER);
		product.setProductSpecifications(specifications);
		product.setAvailable(true);
		product.setPrice(BigDecimal.TEN);
		product.setSku(code);
		product.setQuantity(100);
		/**
		ProductDescription productDescription = new ProductDescription();
		productDescription.setDescription("TEST");
		productDescription.setName("TestName");
		productDescription.setLanguage("en");
		product.getDescriptions().add(productDescription);
		**/

		final HttpEntity<PersistableProduct> entity = new HttpEntity<>(product, getHeader());

		final ResponseEntity<Entity> response = testRestTemplate.postForEntity(
				"/api/v1/private/product?store=" + Constants.DEFAULT_STORE, entity, Entity.class);
		assertThat(response.getStatusCode(), is(CREATED));

		final HttpEntity<String> httpEntity = new HttpEntity<>(getHeader());

		String apiUrl = "/api/v2/product/" + code;

		ResponseEntity<ReadableProduct> readableProduct = testRestTemplate.exchange(apiUrl, HttpMethod.GET, httpEntity,
				ReadableProduct.class);
		assertThat(readableProduct.getStatusCode(), is(OK));

		return readableProduct.getBody();
	}

	protected ReadableShoppingCart sampleCart() {

		ReadableProduct product = sampleProduct("sampleCart");
		assertNotNull(product);

		PersistableShoppingCartItem cartItem = new PersistableShoppingCartItem();
		cartItem.setProduct(product.getSku());
		cartItem.setQuantity(1);

		final HttpEntity<PersistableShoppingCartItem> cartEntity = new HttpEntity<>(cartItem, getHeader());
		final ResponseEntity<ReadableShoppingCart> response = testRestTemplate
				.postForEntity(String.format("/api/v1/cart/"), cartEntity, ReadableShoppingCart.class);

		assertNotNull(response);
		assertThat(response.getStatusCode(), is(CREATED));

		return response.getBody();
	}

	// ---- Two-store helpers (plan module 0.5) ----
	// Besides the seeded DEFAULT store and its superadmin, tests can use a second store, STORE_B,
	// with its own store admin (group ADMIN). Both are created once per test context through the
	// admin API and reused after that. A cross-store test logs in with storeBAdminHeader(), calls
	// a STORE_A endpoint and expects a client error, with the same call on STORE_B as the
	// positive control (testing strategy, tenant-isolation.md). The helpers live here, not in a
	// subclass: an extra class level changes Spring's context key and starts a second context
	// on the same in-memory database, whose id allocation then clashes with the first.

  protected static final String STORE_A = MerchantStore.DEFAULT_STORE;
  protected static final String STORE_B = "storeb";
  protected static final String STORE_B_ADMIN = "admin@storeb.test";
  /** The admin password policy wants 6 to 12 characters with a digit, a lower and an upper case letter. */
  protected static final String STORE_B_ADMIN_PASSWORD = "StoreB1pass";

  /** Creates store B and its admin if this test context does not have them yet. */
  protected void ensureStoreB() {
    if (!storeExists(STORE_B)) {
      createStore(STORE_B);
    }
    if (!userExists(STORE_B, STORE_B_ADMIN)) {
      createStoreAdmin(STORE_B, STORE_B_ADMIN, STORE_B_ADMIN_PASSWORD);
    }
  }

  /** Authorization header of store B's admin; creates store B first when needed. */
  protected HttpHeaders storeBAdminHeader() {
    ensureStoreB();
    return getHeader(STORE_B_ADMIN, STORE_B_ADMIN_PASSWORD);
  }

  protected boolean storeExists(String code) {
    ResponseEntity<EntityExists> response = testRestTemplate.getForEntity(
        "/api/v1/store/unique?code=" + code, EntityExists.class);
    return response.getBody() != null && response.getBody().isExists();
  }

  protected void createStore(String code) {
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

    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/store/",
        HttpMethod.POST, new HttpEntity<>(store, getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), "creating store " + code + ": " + response.getBody());
  }

  protected boolean userExists(String storeCode, String userName) {
    UniqueEntity query = new UniqueEntity();
    query.setUnique(userName);
    query.setMerchant(storeCode);
    ResponseEntity<EntityExists> response = testRestTemplate.exchange(
        "/api/v1/private/user/unique", HttpMethod.POST,
        new HttpEntity<>(query, getHeader()), EntityExists.class);
    return response.getStatusCode().is2xxSuccessful() && response.getBody() != null
        && response.getBody().isExists();
  }

  protected void createStoreAdmin(String storeCode, String userName, String password) {
    PersistableUser user = new PersistableUser();
    user.setUserName(userName);
    user.setEmailAddress(userName);
    user.setFirstName("Store");
    user.setLastName("Admin");
    user.setDefaultLanguage("en");
    user.setPassword(password);
    user.setRepeatPassword(password);
    user.setStore(storeCode);
    user.setActive(true);
    PersistableGroup group = new PersistableGroup();
    group.setName("ADMIN");
    user.getGroups().add(group);

    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/?store=" + storeCode,
        HttpMethod.POST, new HttpEntity<>(user, getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), "creating admin of " + storeCode + ": " + response.getBody());
  }
}
