package com.salesmanager.core.business.services.customer;

import java.util.List;

import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference.Category;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference.Channel;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference.Source;

/**
 * Promotional e-mail choices on a customer's account (customer frontend Phase 5b, D11). Choices
 * are off unless a row says otherwise. Nothing in this phase sends promotional messages; {@link
 * #isOptedIn} is the one read a future sender would use.
 */
public interface CommunicationPreferenceService {

	/** One choice: a store id, or null for Lylac-One itself. */
	record Choice(Integer merchantId, Channel channel, Category category, boolean optedIn) {
	}

	/** Thrown for a choice that names a store the customer is not linked to, or a choice given twice. */
	class InvalidChoiceException extends RuntimeException {
		private static final long serialVersionUID = 1L;

		public InvalidChoiceException(String message) {
			super(message);
		}
	}

	List<CustomerCommunicationPreference> list(Long customerId);

	/** The stores whose rows the customer may set: the stores they are linked to. */
	List<Integer> linkedStores(Long customerId);

	/**
	 * Replaces the customer's choices with these, recording the consent wording's version, where
	 * the choice was made and when. A choice left out is removed, which means "no".
	 */
	List<CustomerCommunicationPreference> replace(Customer customer, String consentTextVersion, Source source,
			List<Choice> choices);

	boolean isOptedIn(Long customerId, Integer merchantId, Channel channel, Category category);

	void deleteAll(Long customerId);
}
