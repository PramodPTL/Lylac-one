package com.salesmanager.core.business.services.customer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.repositories.customer.CustomerFavouriteStoreRepository;
import com.salesmanager.core.business.repositories.customer.CustomerRepository;
import com.salesmanager.core.model.customer.CustomerFavouriteStore;

/** The signed-in customer's favourite pharmacies (brand site plan, module 6.6). */
@Service
public class CustomerFavouriteStoreService {

	public static final int MAX = 100;

	/** The customer already has {@link #MAX} favourites. */
	public static class ListFull extends RuntimeException {
		private static final long serialVersionUID = 1L;

		public ListFull() {
			super("You can keep at most " + MAX + " favourite pharmacies. Remove one first.");
		}
	}

	private final CustomerFavouriteStoreRepository favourites;
	private final CustomerRepository customers;

	public CustomerFavouriteStoreService(CustomerFavouriteStoreRepository favourites, CustomerRepository customers) {
		this.favourites = favourites;
		this.customers = customers;
	}

	/** Newest first. */
	@Transactional(readOnly = true)
	public List<CustomerFavouriteStore> list(Long customerId) {
		return favourites.findByOwner(customerId);
	}

	/** True when it was added, false when it was there already. */
	@Transactional
	public boolean add(Long customerId, Integer merchantId) {
		// One customer's adds run one after the other, so the limit and the unique key hold.
		if (customers.lockById(customerId).isEmpty()) {
			throw new IllegalArgumentException("No customer " + customerId);
		}
		if (favourites.existsByOwnerAndStore(customerId, merchantId)) {
			return false;
		}
		if (favourites.countByOwner(customerId) >= MAX) {
			throw new ListFull();
		}
		favourites.saveAndFlush(new CustomerFavouriteStore(customerId, merchantId, Instant.now().truncatedTo(ChronoUnit.MICROS)));
		return true;
	}

	@Transactional
	public void remove(Long customerId, Integer merchantId) {
		favourites.deleteByOwnerAndStore(customerId, merchantId);
	}
}
