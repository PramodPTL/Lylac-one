package com.salesmanager.core.business.exception;

/**
 * An offer code that cannot be used (storefront plan §11.4): its {@code errorCode} is one of
 * OFFER_NOT_FOUND, OFFER_NOT_STARTED, OFFER_ENDED, OFFER_MIN_ORDER, OFFER_NO_ELIGIBLE_ITEMS,
 * OFFER_SIGN_IN, OFFER_USED_UP or OFFER_CUSTOMER_LIMIT, and its message is words for the customer.
 */
public class OfferRefusedException extends ServiceException {

	private static final long serialVersionUID = 1L;

	public static final int EXCEPTION_OFFER_REFUSED = 130;

	private final String errorCode;

	public OfferRefusedException(String errorCode, String message) {
		super(EXCEPTION_OFFER_REFUSED, message, errorCode);
		this.errorCode = errorCode;
	}

	public String getErrorCode() {
		return errorCode;
	}
}
