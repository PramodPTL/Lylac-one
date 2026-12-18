package com.salesmanager.core.business.services.customer;

import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerStore.LinkSource;
import com.salesmanager.core.model.merchant.MerchantStore;

/** Which stores a customer has used (ADR 0017). */
public interface CustomerStoreService {

	/** Records that the customer used the store. Does nothing when the link already exists. */
	void link(Customer customer, MerchantStore store, LinkSource source);

	boolean isLinked(Customer customer, MerchantStore store);
}
