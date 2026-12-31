package com.salesmanager.shop.model.storefront.directory;

import java.io.Serializable;

/** A pharmacy on one of Lylac-One's own lists: only what its public store page shows anyway. */
public record ReadableDirectoryStore(String code, String name, String slug, String city, String address,
		boolean acceptingOrders) implements Serializable {
}
