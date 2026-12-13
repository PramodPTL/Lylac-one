package com.salesmanager.core.business.services.search;

import java.util.List;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.model.catalog.product.ProductList;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;

/**
 * Product search backed by the database (store-scoped product name / SKU query).
 * Every method is restricted to the given {@link MerchantStore}.
 */
public interface SearchService {

	/**
	 * Products of the store whose name (in the language) contains the query,
	 * or, when no name matches, whose SKU contains the query.
	 */
	ProductList search(MerchantStore store, Language language, String query, int count, int start)
			throws ServiceException;

	/**
	 * Distinct product names of the store that contain the query. Used by auto-complete.
	 */
	List<String> searchKeywords(MerchantStore store, Language language, String query, int count)
			throws ServiceException;

}
