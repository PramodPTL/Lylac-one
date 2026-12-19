package com.salesmanager.core.model.customer;

import java.time.Instant;

/** One line of a customer's shop history with the public store columns a card shows. */
public record ShopHistoryEntry(Integer storeId, String storeCode, String storeName, String slug, String logo,
		String status, Boolean acceptingOrders, Instant lastInteractionAt) {
}
