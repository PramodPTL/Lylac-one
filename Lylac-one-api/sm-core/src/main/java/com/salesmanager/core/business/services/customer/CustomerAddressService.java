package com.salesmanager.core.business.services.customer;

import java.util.List;
import java.util.Optional;

import com.salesmanager.core.model.customer.CustomerAddress;

/**
 * A customer's address book (ADR 0041, customer frontend Phase 3b). Every method takes the
 * owner's id and touches only that customer's rows; an id of another customer is "not found".
 * The default address is mirrored into the customer's embedded billing and delivery address in
 * the same transaction.
 */
public interface CustomerAddressService {

	/** The most addresses one customer may keep. */
	int MAX_ADDRESSES = 10;

	/** Thrown when an address id is not one of the customer's. */
	class NotFound extends RuntimeException {
		private static final long serialVersionUID = 1L;

		public NotFound(Long id) {
			super("Address not found with id " + id);
		}
	}

	/** Thrown when the customer already keeps {@link #MAX_ADDRESSES} addresses. */
	class LimitReached extends RuntimeException {
		private static final long serialVersionUID = 1L;

		public LimitReached() {
			super("You can keep at most " + MAX_ADDRESSES + " addresses");
		}
	}

	/** The customer's addresses, the default first, then the most recently changed. */
	List<CustomerAddress> list(Long customerId);

	Optional<CustomerAddress> get(Long customerId, Long id);

	/** Adds an address; the first one, or one marked default, becomes the default. */
	CustomerAddress create(Long customerId, CustomerAddress values, boolean makeDefault);

	/** Replaces an address's fields; the mirror follows when it is the default. */
	CustomerAddress update(Long customerId, Long id, CustomerAddress values);

	/** Deletes an address; when it was the default, the most recently changed other one becomes the default. */
	void delete(Long customerId, Long id);

	/** Makes the address the default and mirrors it into the customer's embedded address. */
	void setDefault(Long customerId, Long id);

	/**
	 * After the embedded address was saved the old way (PATCH /auth/customer/address): the default
	 * address takes its values, or one is created when the book is empty.
	 */
	void syncDefaultFromCustomer(Long customerId);

	/** Removes every address of a customer (account deletion). */
	void deleteAll(Long customerId);
}
