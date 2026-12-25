package com.salesmanager.core.business.repositories.catalog.category;

import java.util.List;

import com.salesmanager.core.model.catalog.category.Category;
import com.salesmanager.core.model.merchant.MerchantStore;

public interface CategoryRepositoryCustom {

	/**
	 * Category id and the number of that store's published products in it (available, and its
	 * available date unset or come), for the given categories only. Storefront plan §8.4.
	 */
	List<Object[]> countPublishedProductsByCategories(MerchantStore store, List<Long> categoryIds);

	List<Object[]> countProductsByCategories(MerchantStore store,
			List<Long> categoryIds);

	List<Category> listByStoreAndParent(MerchantStore store, Category category);
	
	List<Category> listByProduct(MerchantStore store, Long product);

}
