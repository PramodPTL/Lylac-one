package com.salesmanager.shop.store.api.v1.storefront;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.storefront.directory.StoreDirectoryService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.model.storefront.directory.DirectoryListing;
import com.salesmanager.shop.model.storefront.directory.ReadableDirectoryProductList;
import com.salesmanager.shop.model.storefront.directory.ReadableDirectoryStoreList;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.facade.storefront.StoreDirectoryFacade;
import com.salesmanager.shop.utils.AuthorizationUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;

/**
 * The pharmacies that agreed to be listed, their products across pharmacies, and the setting itself
 * (brand site plan, modules 6.1, 6.2 and 8.1). The public lists hold only what a listed pharmacy's
 * own store page shows.
 */
@RestController
@RequestMapping("/api/v1")
public class StoreDirectoryApi {

	/** Agreeing to be listed is the owner's decision, so store staff may not make it. */
	private static final List<String> GROUPS = List.of(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN,
			Constants.GROUP_ADMIN_RETAILER);

	private final StoreDirectoryFacade directory;
	private final MerchantStoreService stores;
	private final AuthorizationUtils authorization;

	public StoreDirectoryApi(StoreDirectoryFacade directory, MerchantStoreService stores, AuthorizationUtils authorization) {
		this.directory = directory;
		this.stores = stores;
		this.authorization = authorization;
	}

	@GetMapping("/directory/products")
	@Operation(summary = "Products sold without a prescription, of every listed pharmacy; sort by name or newest")
	public ReadableDirectoryProductList products(@RequestParam(required = false) String q,
			@RequestParam(required = false) String sort, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer count, @Parameter(hidden = true) Language language) {
		return directory.products(q, sort, page, count, language);
	}

	@GetMapping("/directory/stores")
	@Operation(summary = "The listed pharmacies, by name, in one city or in all")
	public ReadableDirectoryStoreList stores(@RequestParam(required = false) String city,
			@RequestParam(required = false) String q, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer count) {
		return directory.stores(city, q, page, count);
	}

	@GetMapping("/directory/cities")
	@Operation(summary = "The cities with listed pharmacies, and how many each has")
	public List<StoreDirectoryService.City> cities() {
		return directory.cities();
	}

	@GetMapping("/private/store/{code}/directory")
	@Operation(summary = "Whether the store agreed to be listed on Lylac-One's own pages")
	public DirectoryListing get(@PathVariable String code) {
		return directory.listing(adminStore(code));
	}

	@PutMapping("/private/store/{code}/directory")
	@Operation(summary = "Lists the store on Lylac-One's own pages, or takes it off")
	public DirectoryListing save(@PathVariable String code, @RequestBody DirectoryListing body) {
		MerchantStore store = adminStore(code);
		return directory.setListing(store, body, authorization.authenticatedUser());
	}

	private MerchantStore adminStore(String code) {
		String user = authorization.authenticatedUser();
		MerchantStore store;
		try {
			store = stores.getByCode(code);
		} catch (ServiceException e) {
			store = null;
		}
		if (store == null) {
			throw new ResourceNotFoundException("Store " + code + " not found");
		}
		authorization.authorizeUser(user, GROUPS, store);
		return store;
	}
}
