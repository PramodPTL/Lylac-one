package com.salesmanager.shop.model.store;

import java.util.Map;

/** Counts for one store's dashboard. {@code ordersByStatus} names every order status. */
public record ReadableStoreStatistics(Products products, Orders orders, long customers) {

	/** {@code listed}: shown to shoppers. {@code outOfStock}: no stock left in any inventory entry. */
	public record Products(long total, long listed, long outOfStock) {
	}

	public record Orders(long total, Map<String, Long> ordersByStatus) {
	}
}
