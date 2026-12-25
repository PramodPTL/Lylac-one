package com.salesmanager.core.business.exception;

/**
 * A review step the rules refuse (storefront plan §9.3): NOT_FOUND for something that is not the
 * caller's, CONFLICT for a state that forbids it (not delivered, already reviewed, edit window
 * over), INVALID for a value (prescription product, text), TOO_MANY for the daily limit.
 */
public class ReviewRefusedException extends StorefrontRuleException {

	private static final long serialVersionUID = 1L;

	public ReviewRefusedException(Reason reason, String errorCode, String message) {
		super(reason, errorCode, message);
	}
}
