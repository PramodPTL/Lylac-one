package com.salesmanager.core.model.storefront.analytics;

/** What an event is about. NONE is stored as ''. */
public enum StorefrontEventTarget {
	NONE(""),
	SECTION("SECTION"),
	PRODUCT("PRODUCT"),
	TERM("TERM"),
	OFFER("OFFER");

	private final String stored;

	StorefrontEventTarget(String stored) {
		this.stored = stored;
	}

	public String stored() {
		return stored;
	}
}
