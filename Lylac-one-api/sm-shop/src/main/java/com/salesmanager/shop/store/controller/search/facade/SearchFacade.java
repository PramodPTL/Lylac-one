package com.salesmanager.shop.store.controller.search.facade;

import com.salesmanager.shop.model.catalog.ReadableSearchProductList;

import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;

import com.salesmanager.shop.model.catalog.SearchProductRequest;
import com.salesmanager.shop.model.entity.ValueList;

/**
 * Product search for a store. Backed by the database since the OpenSearch module was
 * removed (ADR 0007, Q4).
 * @author c.samson
 *
 */
public interface SearchFacade {


	/**
	 * Kept for the admin endpoint POST /api/v1/private/system/search/index. Database
	 * search needs no index, so this does nothing.
	 * @param store
	 * @throws Exception
	 */
	public void indexAllData(MerchantStore store) throws Exception;

	/**
	 * Searches the products of the store by name, then by SKU. Products are mapped like GET /api/v1/products.
	 * @param searchRequest
	 * @return
	 */
	ReadableSearchProductList search(MerchantStore store, Language language, SearchProductRequest searchRequest);

	/**
	 * List of keywords / autocompletes for a given word being typed
	 * @param query
	 * @param store
	 * @param language
	 * @return
	 */
	ValueList autocompleteRequest(String query, MerchantStore store, Language language);
}
