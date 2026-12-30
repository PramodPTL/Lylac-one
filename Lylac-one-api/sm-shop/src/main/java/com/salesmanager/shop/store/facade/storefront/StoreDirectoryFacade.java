package com.salesmanager.shop.store.facade.storefront;

import java.util.List;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.services.storefront.directory.StoreDirectoryService;
import com.salesmanager.core.business.services.storefront.directory.StoreDirectoryService.ProductOrder;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.storefront.directory.StoreDirectoryListing;
import com.salesmanager.shop.mapper.catalog.product.ReadableProductMapper;
import com.salesmanager.shop.model.storefront.directory.DirectoryListing;
import com.salesmanager.shop.model.storefront.directory.ReadableDirectoryProduct;
import com.salesmanager.shop.model.storefront.directory.ReadableDirectoryProductList;
import com.salesmanager.shop.model.storefront.directory.ReadableDirectoryStore;
import com.salesmanager.shop.model.storefront.directory.ReadableDirectoryStoreList;
import com.salesmanager.shop.store.api.ListParams;
import com.salesmanager.shop.store.api.exception.RestApiException;

/** Lylac-One's lists of pharmacies that agreed to be listed (brand site plan, modules 6.1, 6.2, 8.1). */
@Service
public class StoreDirectoryFacade {

	/** Longer search text finds nothing and only costs time. */
	private static final int QUERY_MAX = 100;

	private final StoreDirectoryService directory;
	private final ReadableProductMapper productMapper;

	public StoreDirectoryFacade(StoreDirectoryService directory, ReadableProductMapper productMapper) {
		this.directory = directory;
		this.productMapper = productMapper;
	}

	public DirectoryListing listing(MerchantStore store) {
		return view(directory.listing(store));
	}

	public DirectoryListing setListing(MerchantStore store, DirectoryListing body, String user) {
		if (body == null || body.listed() == null) {
			throw new RestApiException("Send listed as true or false");
		}
		return view(directory.setListed(store, body.listed(), StringUtils.left(user, 100)));
	}

	private static DirectoryListing view(Optional<StoreDirectoryListing> listing) {
		return new DirectoryListing(listing.isPresent(), listing.map(row -> row.getListedAt().toString()).orElse(null));
	}

	@Transactional(readOnly = true)
	public ReadableDirectoryProductList products(String q, String sort, Integer page, Integer count, Language language) {
		int rows = ListParams.count(count, null, 24);
		Page<Product> found = directory.products(query(q), ListParams.sort(sort, ProductOrder.class, ProductOrder.NAME),
				ListParams.page(page), rows);
		List<ReadableDirectoryProduct> list = found.stream().map(product -> {
			MerchantStore store = product.getMerchantStore();
			return new ReadableDirectoryProduct(view(store),
					productMapper.convert(product, store, language != null ? language : store.getDefaultLanguage()));
		}).toList();
		return new ReadableDirectoryProductList(list, found.getTotalElements(), ListParams.totalPages(found.getTotalElements(), rows));
	}

	@Transactional(readOnly = true)
	public ReadableDirectoryStoreList stores(String city, String q, Integer page, Integer count) {
		int rows = ListParams.count(count, null, 24);
		Page<MerchantStore> found = directory.stores(query(city), query(q), ListParams.page(page), rows);
		return new ReadableDirectoryStoreList(found.stream().map(StoreDirectoryFacade::view).toList(), found.getTotalElements(),
				ListParams.totalPages(found.getTotalElements(), rows));
	}

	public List<StoreDirectoryService.City> cities() {
		return directory.cities();
	}

	static ReadableDirectoryStore view(MerchantStore store) {
		return new ReadableDirectoryStore(store.getCode(), store.getStorename(), store.getStoreSlug(),
				StringUtils.trimToNull(store.getStorecity()), StringUtils.trimToNull(store.getStoreaddress()),
				!Boolean.FALSE.equals(store.getAcceptingOrders()));
	}

	private static String query(String text) {
		String clean = StringUtils.trimToEmpty(text);
		if (clean.length() > QUERY_MAX) {
			throw new RestApiException(ListParams.FILTER_ERROR, "Search with at most " + QUERY_MAX + " characters");
		}
		return clean;
	}
}
