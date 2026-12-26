package com.salesmanager.core.model.storefront.analytics;

/**
 * What the storefront may count (storefront plan §16.3). Orders are not here: they come from the
 * order tables, not from the browser.
 */
public enum StorefrontEvent {
	SECTION_SEEN(StorefrontEventTarget.SECTION),
	BANNER_CLICK(StorefrontEventTarget.SECTION),
	PRODUCT_VIEW(StorefrontEventTarget.PRODUCT),
	ADD_TO_CART(StorefrontEventTarget.PRODUCT),
	/** A search; its words are kept only when they are a product, category or brand name of the store. */
	SEARCH(StorefrontEventTarget.TERM),
	SEARCH_NO_RESULT(StorefrontEventTarget.NONE),
	OFFER_COPIED(StorefrontEventTarget.OFFER),
	OFFER_APPLIED(StorefrontEventTarget.OFFER),
	CHECKOUT_STARTED(StorefrontEventTarget.NONE);

	private final StorefrontEventTarget target;

	StorefrontEvent(StorefrontEventTarget target) {
		this.target = target;
	}

	public StorefrontEventTarget target() {
		return target;
	}
}
