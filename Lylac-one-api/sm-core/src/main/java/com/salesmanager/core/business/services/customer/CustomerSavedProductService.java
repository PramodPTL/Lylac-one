package com.salesmanager.core.business.services.customer;

import java.util.List;

import com.salesmanager.core.model.customer.CustomerSavedProduct;
import com.salesmanager.core.model.customer.CustomerSavedProduct.ListType;

/**
 * A customer's saved lists (ADR 0042, customer frontend Phase 2a). Every method takes the owner's
 * id and touches only that customer's rows. The caller checks the product and its store first.
 */
public interface CustomerSavedProductService {

	/** The most products one list may hold (decision D2). */
	int MAX_PER_LIST = 100;

	/** Thrown when the list already holds {@link #MAX_PER_LIST} products. */
	class ListFull extends RuntimeException {
		private static final long serialVersionUID = 1L;

		public ListFull() {
			super("A list can hold at most " + MAX_PER_LIST + " products");
		}
	}

	/** The list, newest first. */
	List<CustomerSavedProduct> list(Long customerId, ListType list);

	/**
	 * Adds the product, or keeps it where it is when already saved (the quantity is updated for
	 * saved for later). Returns true when a row was added.
	 */
	boolean save(Long customerId, ListType list, Long productId, Integer merchantId, String sku, int quantity);

	/** Removes the product from the list; nothing happens when it is not there. */
	void remove(Long customerId, ListType list, Long productId);

	/** Removes every saved product of a customer (account deletion). */
	void deleteAll(Long customerId);
}
