package com.salesmanager.test.repositories.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.services.search.SearchService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.ProductList;
import com.salesmanager.core.model.catalog.product.availability.ProductAvailability;
import com.salesmanager.core.model.catalog.product.description.ProductDescription;
import com.salesmanager.core.model.catalog.product.price.ProductPrice;
import com.salesmanager.core.model.catalog.product.price.ProductPriceDescription;
import com.salesmanager.core.model.catalog.product.type.ProductType;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.test.common.AbstractSalesManagerCoreTestCase;

/**
 * Store isolation for the database product search that replaced OpenSearch
 * (POST /api/v1/search and /search/autocomplete). A search in one store must never
 * return another store's products, by name, by SKU or in auto-complete.
 */
public class ProductSearchCrossStoreTest extends AbstractSalesManagerCoreTestCase {

	private static final String OTHER_STORE = "XSEARCH2";

	@Inject
	private SearchService searchService;

	@Test
	public void searchNeverReturnsAnotherStoresProducts() throws Exception {
		Language en = languageService.getByCode(ENGLISH_LANGUAGE_CODE);
		MerchantStore defaultStore = merchantService.getByCode(MerchantStore.DEFAULT_STORE);
		MerchantStore otherStore = otherStore(en);

		Product mine = product(defaultStore, en, "XSRCH-DEF-1", "Crosscheck Paracetamol Default");
		Product theirs = product(otherStore, en, "XSRCH-OTH-1", "Crosscheck Paracetamol Other");

		// by name
		assertEquals(ids(mine), ids(searchService.search(defaultStore, en, "crosscheck paracetamol", 20, 0)));
		assertEquals(ids(theirs), ids(searchService.search(otherStore, en, "crosscheck paracetamol", 20, 0)));

		// by SKU (no name matches): the other store's SKU is not visible
		assertEquals(ids(mine), ids(searchService.search(defaultStore, en, "xsrch-def", 20, 0)));
		assertTrue(ids(searchService.search(defaultStore, en, "xsrch-oth", 20, 0)).isEmpty());
		assertTrue(ids(searchService.search(otherStore, en, "xsrch-def", 20, 0)).isEmpty());

		// auto-complete
		List<String> defaultKeywords = searchService.searchKeywords(defaultStore, en, "crosscheck", 15);
		List<String> otherKeywords = searchService.searchKeywords(otherStore, en, "crosscheck", 15);
		assertEquals(1, defaultKeywords.size());
		assertEquals("Crosscheck Paracetamol Default", defaultKeywords.get(0));
		assertEquals(1, otherKeywords.size());
		assertEquals("Crosscheck Paracetamol Other", otherKeywords.get(0));
	}

	/**
	 * Public search lists published products only: an unpublished product, or one whose available
	 * date is still to come, is never returned by name, by SKU or in auto-complete (release 0).
	 */
	@Test
	public void searchNeverReturnsUnpublishedProducts() throws Exception {
		Language en = languageService.getByCode(ENGLISH_LANGUAGE_CODE);
		MerchantStore defaultStore = merchantService.getByCode(MerchantStore.DEFAULT_STORE);

		Product published = product(defaultStore, en, "XPUB-ON-1", "Hiddencheck Cetirizine Published");
		product(defaultStore, en, "XPUB-OFF-1", "Hiddencheck Cetirizine Unpublished", false, new Date());
		product(defaultStore, en, "XPUB-LATER-1", "Hiddencheck Cetirizine Later", true,
				new Date(System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000));

		assertEquals(ids(published), ids(searchService.search(defaultStore, en, "hiddencheck cetirizine", 20, 0)));
		assertTrue(ids(searchService.search(defaultStore, en, "xpub-off", 20, 0)).isEmpty());
		assertTrue(ids(searchService.search(defaultStore, en, "xpub-later", 20, 0)).isEmpty());

		List<String> keywords = searchService.searchKeywords(defaultStore, en, "hiddencheck", 15);
		assertEquals(1, keywords.size());
		assertEquals("Hiddencheck Cetirizine Published", keywords.get(0));
	}

	private static List<Long> ids(Product... products) {
		List<Long> ids = new ArrayList<>();
		for (Product p : products) {
			ids.add(p.getId());
		}
		return ids;
	}

	private static List<Long> ids(ProductList list) {
		if (list.getProducts() == null) {
			return new ArrayList<>();
		}
		return list.getProducts().stream().map(Product::getId).distinct().collect(Collectors.toList());
	}

	private MerchantStore otherStore(Language en) throws Exception {
		MerchantStore existing = merchantService.getByCode(OTHER_STORE);
		if (existing != null) {
			return existing;
		}
		MerchantStore defaultStore = merchantService.getByCode(MerchantStore.DEFAULT_STORE);
		MerchantStore store = new MerchantStore();
		store.setCode(OTHER_STORE);
		store.setStorename("Cross search store");
		store.setCountry(defaultStore.getCountry());
		store.setCurrency(defaultStore.getCurrency());
		store.setZone(defaultStore.getZone());
		store.setDefaultLanguage(en);
		List<Language> languages = new ArrayList<>();
		languages.add(en);
		store.setLanguages(languages);
		store.setInBusinessSince(new Date());
		store.setStorephone("888-888-8888");
		store.setStorecity("My city");
		store.setStoreaddress("1 Test street");
		store.setStorepostalcode("H2H-2H2");
		store.setStoreEmailAddress("cross@example.test");
		store.setDomainName("localhost");
		store.setStoreTemplate("december");
		merchantService.create(store);
		return merchantService.getByCode(OTHER_STORE);
	}

	private Product product(MerchantStore store, Language en, String sku, String name) throws Exception {
		return product(store, en, sku, name, true, new Date());
	}

	private Product product(MerchantStore store, Language en, String sku, String name, boolean available,
			Date dateAvailable) throws Exception {
		Product product = new Product();
		product.setSku(sku);
		product.setMerchantStore(store);
		product.setType(productTypeService.getProductType(ProductType.GENERAL_TYPE));
		product.setAvailable(available);
		product.setDateAvailable(dateAvailable);

		ProductDescription description = new ProductDescription();
		description.setName(name);
		description.setLanguage(en);
		description.setProduct(product);
		product.getDescriptions().add(description);

		ProductAvailability availability = new ProductAvailability();
		availability.setProductDateAvailable(new Date());
		availability.setProductQuantity(10);
		availability.setRegion("*");
		availability.setAvailable(true);
		availability.setProduct(product);
		availability.setMerchantStore(store);

		ProductPrice price = new ProductPrice();
		price.setDefaultPrice(true);
		price.setProductPriceAmount(new BigDecimal("10.00"));
		price.setProductAvailability(availability);
		ProductPriceDescription priceDescription = new ProductPriceDescription();
		priceDescription.setName("Base price");
		priceDescription.setProductPrice(price);
		priceDescription.setLanguage(en);
		price.getDescriptions().add(priceDescription);
		availability.getPrices().add(price);
		product.getAvailabilities().add(availability);

		productService.saveProduct(product);
		return product;
	}
}
