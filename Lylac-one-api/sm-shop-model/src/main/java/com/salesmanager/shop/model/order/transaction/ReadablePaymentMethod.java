package com.salesmanager.shop.model.order.transaction;

import java.io.Serializable;

/**
 * A payment method a store accepts at checkout (GET /api/v1/payment/methods, plan module 5.3).
 * Only the module code, its payment type and whether it is preselected: never the module's
 * settings or keys.
 */
public class ReadablePaymentMethod implements Serializable {

	private static final long serialVersionUID = 1L;

	/** The payment module code to send back as payment.paymentModule, such as "cod". */
	private String code;
	/** The payment type the order is recorded with, such as "COD". */
	private String paymentType;
	private boolean defaultSelected;

	public String getCode() {
		return code;
	}

	public void setCode(String code) {
		this.code = code;
	}

	public String getPaymentType() {
		return paymentType;
	}

	public void setPaymentType(String paymentType) {
		this.paymentType = paymentType;
	}

	public boolean isDefaultSelected() {
		return defaultSelected;
	}

	public void setDefaultSelected(boolean defaultSelected) {
		this.defaultSelected = defaultSelected;
	}
}
