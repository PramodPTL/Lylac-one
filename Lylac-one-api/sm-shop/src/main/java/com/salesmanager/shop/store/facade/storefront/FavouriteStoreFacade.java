package com.salesmanager.shop.store.facade.storefront;

import java.util.List;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.customer.CustomerFavouriteStoreService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.merchant.StoreAvailability;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.model.storefront.directory.ReadableDirectoryStore;
import com.salesmanager.shop.store.api.exception.ConflictException;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;

/**
 * A customer's favourite pharmacies (brand site plan, module 6.6). Any pharmacy with a visible store
 * page can be one, whether or not it is listed in the directory; a hidden one is left out.
 */
@Service
public class FavouriteStoreFacade {

	private final CustomerFavouriteStoreService favourites;
	private final MerchantStoreService stores;

	public FavouriteStoreFacade(CustomerFavouriteStoreService favourites, MerchantStoreService stores) {
		this.favourites = favourites;
		this.stores = stores;
	}

	public List<ReadableDirectoryStore> list(Customer customer) {
		return favourites.list(customer.getId()).stream().map(row -> visible(stores.getById(row.getMerchantId())))
				.flatMap(Optional::stream).map(StoreDirectoryFacade::view).toList();
	}

	/** True when it was added, false when it was there already. */
	public boolean add(Customer customer, String storeCode) {
		MerchantStore store = visible(byCode(storeCode)).orElseThrow(() -> new ResourceNotFoundException("Pharmacy not found"));
		try {
			return favourites.add(customer.getId(), store.getId());
		} catch (CustomerFavouriteStoreService.ListFull e) {
			throw new ConflictException(e.getMessage());
		}
	}

	/** Also when it is not there, or the pharmacy is hidden now. */
	public void remove(Customer customer, String storeCode) {
		MerchantStore store = byCode(storeCode);
		if (store != null) {
			favourites.remove(customer.getId(), store.getId());
		}
	}

	private static Optional<MerchantStore> visible(MerchantStore store) {
		return Optional.ofNullable(store)
				.filter(s -> StringUtils.isNotBlank(s.getStoreSlug()) && StoreAvailability.of(s).isPresent());
	}

	private MerchantStore byCode(String code) {
		try {
			return StringUtils.isBlank(code) ? null : stores.getByCode(code.trim());
		} catch (ServiceException e) {
			return null;
		}
	}
}
