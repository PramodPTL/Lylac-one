package com.salesmanager.core.model.customer;

import java.time.Instant;

/**
 * The public store columns a shop card shows, with the customer's last interaction when the card
 * comes from their history. {@code domainName} only serves to build the logo address.
 */
public record ShopHistoryEntry(Integer storeId, String storeCode, String storeName, String slug, String logo,
		String domainName, String status, Boolean acceptingOrders, Instant lastInteractionAt) {

	/** A store on its own, not from a customer's history. */
	public ShopHistoryEntry(Integer storeId, String storeCode, String storeName, String slug, String logo,
			String domainName, String status, Boolean acceptingOrders) {
		this(storeId, storeCode, storeName, slug, logo, domainName, status, acceptingOrders, null);
	}
}
