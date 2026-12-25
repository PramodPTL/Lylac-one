package com.salesmanager.shop.store.api.exception;

/**
 * A storefront feature whose switch is off (ADR 0044): answered as 404, as if the route did not
 * exist, so nothing about the feature can be read or changed until it is switched on.
 */
public class FeatureOffException extends ResourceNotFoundException {

	private static final long serialVersionUID = 1L;

	public FeatureOffException() {
		super("This feature is not available.");
	}
}
