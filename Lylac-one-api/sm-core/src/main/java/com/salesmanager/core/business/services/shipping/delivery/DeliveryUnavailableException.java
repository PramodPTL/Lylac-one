package com.salesmanager.core.business.services.shipping.delivery;

import com.salesmanager.core.business.exception.ServiceException;

/**
 * The customer chose delivery or pickup and the store cannot do it for this order (ADR 0020).
 * The message is written for the customer.
 */
public class DeliveryUnavailableException extends ServiceException {

	private static final long serialVersionUID = 1L;

	public DeliveryUnavailableException(String message) {
		super(EXCEPTION_VALIDATION, message);
	}
}
