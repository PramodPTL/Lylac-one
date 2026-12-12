package com.salesmanager.shop.store.controller.search.facade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import javax.inject.Inject;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Validate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.inventory.ProductInventoryService;
import com.salesmanager.core.business.services.search.SearchService;
import com.salesmanager.core.model.catalog.category.Category;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.ProductList;
import com.salesmanager.core.model.catalog.product.attribute.ProductAttribute;
import com.salesmanager.core.model.catalog.product.description.ProductDescription;
import com.salesmanager.core.model.catalog.product.image.ProductImage;
import com.salesmanager.core.model.catalog.product.inventory.ProductInventory;
import com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer;
import com.salesmanager.core.model.catalog.product.variant.ProductVariant;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.catalog.SearchItem;
import com.salesmanager.shop.model.catalog.SearchProductRequest;
import com.salesmanager.shop.model.entity.ValueList;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;

/**
 * Database product search (ADR 0007, Q4). Results are always limited to the request's
 * MerchantStore by {@link SearchService}. Each hit is mapped to the same fields the
 * former OpenSearch document carried, so the JSON response is unchanged.
 */
@Service("searchFacade")
public class SearchFacadeImpl implements SearchFacade {

	private static final Logger LOGGER = LoggerFactory.getLogger(SearchFacadeImpl.class);

	private final static int AUTOCOMPLETE_ENTRIES_COUNT = 15;

	private final static String QTY = "QTY";
	private final static String PRICE = "PRICE";
	private final static String DISCOUNT_PRICE = "DISCOUNT";
	private final static String SKU = "SKU";
	private final static String VSKU = "VSKU";

	@Inject
	private SearchService searchService;

	@Inject
	private ProductInventoryService productInventoryService;

	@Override
	public void indexAllData(MerchantStore store) throws Exception {
		LOGGER.info("Search index request for store [{}] ignored: search uses the database",
				store == null ? null : store.getCode());
	}

	@Override
	public List<SearchItem> search(MerchantStore store, Language language, SearchProductRequest searchRequest) {
		Validate.notNull(searchRequest.getQuery(), "Search Keyword must not be null");
		Validate.notNull(language, "Language cannot be null");
		Validate.notNull(store, "MerchantStore cannot be null");

		try {
			ProductList products = searchService.search(store, language, searchRequest.getQuery(),
					searchRequest.getCount(), searchRequest.getStart());
			if (products == null || CollectionUtils.isEmpty(products.getProducts())) {
				return Collections.emptyList();
			}
			List<SearchItem> items = new ArrayList<>();
			for (Product product : products.getProducts()) {
				items.add(item(store, language, product));
			}
			return items;
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
	}

	@Override
	public ValueList autocompleteRequest(String word, MerchantStore store, Language language) {
		Validate.notNull(word, "Search Keyword must not be null");
		Validate.notNull(language, "Language cannot be null");
		Validate.notNull(store, "MerchantStore cannot be null");

		List<String> keywords;
		try {
			keywords = searchService.searchKeywords(store, language, word, AUTOCOMPLETE_ENTRIES_COUNT);
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}

		ValueList valueList = new ValueList();
		valueList.setValues(keywords);
		return valueList;
	}

	private SearchItem item(MerchantStore store, Language language, Product product) throws ServiceException {
		String lang = language.getCode();
		ProductDescription description = product.getDescriptions().stream()
				.filter(d -> d.getLanguage() != null && Objects.equals(d.getLanguage().getCode(), lang))
				.findFirst().orElse(null);

		SearchItem item = new SearchItem();
		item.setId(product.getId());
		item.setStore(store.getCode().toLowerCase());
		item.setLanguage(lang);
		if (description != null) {
			item.setName(description.getName());
			item.setDescription(description.getDescription());
			item.setLink(description.getSeUrl());
		}

		List<Map<String, String>> itemInventory = new ArrayList<>();
		itemInventory.add(inventory(product.getSku(), productInventoryService.inventory(product)));
		if (CollectionUtils.isNotEmpty(product.getVariants())) {
			for (ProductVariant variant : product.getVariants()) {
				itemInventory.add(inventory(variant.getSku(), productInventoryService.inventory(variant)));
			}
			item.setVariants(product.getVariants().stream().map(this::variant).collect(Collectors.toList()));
		}
		item.setInventory(itemInventory);

		if (product.getManufacturer() != null) {
			item.setBrand(manufacturer(product.getManufacturer(), lang));
		}
		if (CollectionUtils.isNotEmpty(product.getCategories())) {
			item.setCategory(category(product.getCategories().iterator().next(), lang));
		}
		if (CollectionUtils.isNotEmpty(product.getAttributes())) {
			item.setAttributes(attributes(product, lang));
		}
		if (CollectionUtils.isNotEmpty(product.getImages())) {
			ProductImage image = product.getImages().stream().filter(ProductImage::isDefaultImage).findFirst()
					.orElse(product.getImages().iterator().next());
			item.setImage(image.getProductImage());
		}
		if (product.getProductReviewAvg() != null) {
			item.setReviews(product.getProductReviewAvg().toString());
		}
		return item;
	}

	private Map<String, String> inventory(String sku, ProductInventory inventory) {
		Map<String, String> inventoryMap = new HashMap<>();
		inventoryMap.put(SKU, sku);
		inventoryMap.put(QTY, String.valueOf(inventory.getQuantity()));
		inventoryMap.put(PRICE, String.valueOf(inventory.getPrice().getStringPrice()));
		if (inventory.getPrice().isDiscounted()) {
			inventoryMap.put(DISCOUNT_PRICE, String.valueOf(inventory.getPrice().getStringDiscountedPrice()));
		}
		return inventoryMap;
	}

	private Map<String, String> variant(ProductVariant variant) {
		Map<String, String> variantMap = new HashMap<>();
		if (variant.getVariation() != null) {
			variantMap.put(variant.getVariation().getProductOption().getCode(),
					variant.getVariation().getProductOptionValue().getCode());
		}
		if (variant.getVariationValue() != null) {
			variantMap.put(variant.getVariationValue().getProductOption().getCode(),
					variant.getVariationValue().getProductOptionValue().getCode());
		}
		if (!StringUtils.isBlank(variant.getSku())) {
			variantMap.put(VSKU, variant.getSku());
		}
		return variantMap;
	}

	private String manufacturer(Manufacturer manufacturer, String language) {
		return manufacturer.getDescriptions().stream()
				.filter(d -> d.getLanguage() != null && Objects.equals(d.getLanguage().getCode(), language))
				.map(d -> d.getName()).findFirst().orElse(null);
	}

	private String category(Category category, String language) {
		return category.getDescriptions().stream()
				.filter(d -> d.getLanguage() != null && Objects.equals(d.getLanguage().getCode(), language))
				.map(d -> d.getName()).findFirst().orElse(null);
	}

	private Map<String, String> attributes(Product product, String language) {
		Map<String, String> allAttributes = new HashMap<>();
		for (ProductAttribute attribute : product.getAttributes()) {
			String option = attribute.getProductOption().getDescriptions().stream()
					.filter(a -> a.getLanguage() != null && Objects.equals(a.getLanguage().getCode(), language))
					.map(a -> a.getName()).findFirst().orElse(null);
			String value = attribute.getProductOptionValue().getDescriptions().stream()
					.filter(a -> a.getLanguage() != null && Objects.equals(a.getLanguage().getCode(), language))
					.map(a -> a.getName()).findFirst().orElse(null);
			if (option != null) {
				allAttributes.put(option, value);
			}
		}
		return allAttributes;
	}

}
