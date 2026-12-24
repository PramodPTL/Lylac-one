package com.salesmanager.shop.store.controller.search.facade;

import java.util.List;

import jakarta.inject.Inject;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.Validate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import com.salesmanager.core.business.exception.ConversionException;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.pricing.PricingService;
import com.salesmanager.core.business.services.search.SearchService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.ProductList;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.catalog.ReadableSearchProductList;
import com.salesmanager.shop.model.catalog.SearchProductRequest;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.entity.ValueList;
import com.salesmanager.shop.populator.catalog.ReadableProductPopulator;
import com.salesmanager.shop.store.api.PageSize;
import com.salesmanager.shop.store.api.exception.ConversionRuntimeException;
import com.salesmanager.shop.store.api.exception.ServiceRuntimeException;
import com.salesmanager.shop.utils.ImageFilePath;

/**
 * Database product search (ADR 0007, Q4). Results are always limited to the request's
 * MerchantStore by {@link SearchService}. Products are converted with the same
 * {@link ReadableProductPopulator} as GET /api/v1/products, so the storefront can read
 * {@code products} and {@code count} (owner decision 2026-12-13).
 */
@Service("searchFacade")
public class SearchFacadeImpl implements SearchFacade {

	private static final Logger LOGGER = LoggerFactory.getLogger(SearchFacadeImpl.class);

	private final static int AUTOCOMPLETE_ENTRIES_COUNT = 15;

	@Inject
	private SearchService searchService;

	@Inject
	private PricingService pricingService;

	@Inject
	@Qualifier("img")
	private ImageFilePath imageUtils;

	@Override
	public void indexAllData(MerchantStore store) throws Exception {
		LOGGER.info("Search index request for store [{}] ignored: search uses the database",
				store == null ? null : store.getCode());
	}

	@Override
	public ReadableSearchProductList search(MerchantStore store, Language language,
			SearchProductRequest searchRequest) {
		Validate.notNull(searchRequest.getQuery(), "Search Keyword must not be null");
		Validate.notNull(language, "Language cannot be null");
		Validate.notNull(store, "MerchantStore cannot be null");

		ReadableSearchProductList result = new ReadableSearchProductList();
		ProductList products;
		try {
			products = searchService.search(store, language, searchRequest.getQuery(),
					pageSize(searchRequest.getCount()), Math.max(searchRequest.getStart(), 0));
		} catch (ServiceException e) {
			throw new ServiceRuntimeException(e);
		}
		if (products == null || CollectionUtils.isEmpty(products.getProducts())) {
			return result;
		}

		ReadableProductPopulator populator = new ReadableProductPopulator();
		populator.setPricingService(pricingService);
		populator.setimageUtils(imageUtils);
		try {
			for (Product product : products.getProducts()) {
				result.getProducts().add(populator.populate(product, new ReadableProduct(), store, language));
			}
		} catch (ConversionException e) {
			throw new ConversionRuntimeException(e);
		}
		result.setCount(products.getTotalCount());
		return result;
	}

	/**
	 * One search answers at most {@link PageSize#MAX} products. A count of zero or less used to
	 * mean "every match"; it now gets one row, so no request can ask for the whole catalogue.
	 */
	public static int pageSize(int requested) {
		return Math.max(1, PageSize.cap(requested));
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

}
