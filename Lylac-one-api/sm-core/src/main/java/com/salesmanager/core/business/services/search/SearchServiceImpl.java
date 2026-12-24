package com.salesmanager.core.business.services.search;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import jakarta.inject.Inject;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Validate;
import org.springframework.stereotype.Service;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.ProductCriteria;
import com.salesmanager.core.model.catalog.product.ProductList;
import com.salesmanager.core.model.catalog.product.description.ProductDescription;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;

/**
 * Database product search. Replaces the former OpenSearch module (ADR 0007, Q4).
 * Re-uses the store-scoped {@code ProductRepositoryImpl.listByStore} query, which always
 * filters on {@code merchantStore.id}. It serves only the public search routes, so it returns
 * published products only (customer frontend release 0).
 */
@Service("productSearchService")
public class SearchServiceImpl implements SearchService {

	private final ProductService productService;

	@Inject
	public SearchServiceImpl(ProductService productService) {
		this.productService = productService;
	}

	@Override
	public ProductList search(MerchantStore store, Language language, String query, int count, int start)
			throws ServiceException {
		Validate.notNull(store, "MerchantStore cannot be null");
		Validate.notNull(language, "Language cannot be null");

		if (StringUtils.isBlank(query)) {
			return new ProductList();
		}

		ProductList byName = productService.listByStore(store, language, criteria(language, query, null, count, start));
		if (byName.getTotalCount() > 0) {
			return byName;
		}
		return productService.listByStore(store, language, criteria(language, null, query, count, start));
	}

	@Override
	public List<String> searchKeywords(MerchantStore store, Language language, String query, int count)
			throws ServiceException {
		Validate.notNull(store, "MerchantStore cannot be null");
		Validate.notNull(language, "Language cannot be null");

		List<String> keywords = new ArrayList<>();
		if (StringUtils.isBlank(query)) {
			return keywords;
		}

		ProductList products = productService.listByStore(store, language,
				criteria(language, query, null, count, 0));
		Set<String> names = new LinkedHashSet<>();
		if (CollectionUtils.isNotEmpty(products.getProducts())) {
			for (Product product : products.getProducts()) {
				product.getDescriptions().stream()
						.filter(d -> d.getLanguage() != null
								&& Objects.equals(d.getLanguage().getCode(), language.getCode()))
						.map(ProductDescription::getName)
						.filter(StringUtils::isNotBlank)
						.forEach(names::add);
			}
		}
		for (String name : names) {
			if (count > 0 && keywords.size() >= count) {
				break;
			}
			keywords.add(name);
		}
		return keywords;
	}

	private ProductCriteria criteria(Language language, String name, String sku, int count, int start) {
		ProductCriteria criteria = new ProductCriteria();
		criteria.setOrigin(ProductCriteria.ORIGIN_SHOP);
		criteria.setLanguage(language.getCode());
		// Public search: published products only (available and past their available date).
		criteria.setAvailable(true);
		criteria.setLegacyPagination(true);
		criteria.setStartIndex(Math.max(start, 0));
		criteria.setMaxCount(Math.max(count, 0));
		if (name != null) {
			criteria.setProductName(name);
		}
		if (sku != null) {
			criteria.setCode(sku);
		}
		return criteria;
	}

}
