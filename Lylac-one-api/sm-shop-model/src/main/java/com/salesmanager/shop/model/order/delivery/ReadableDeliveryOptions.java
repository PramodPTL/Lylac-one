package com.salesmanager.shop.model.order.delivery;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Delivery and pickup for one cart (ADR 0020). When {@code configured} is false the store has no
 * delivery settings: there are no options and checkout works as before, with no charge. Otherwise
 * the order is placed with one of the available options' methods, and the amount paid is the
 * cart total plus that option's charge.
 */
public class ReadableDeliveryOptions implements Serializable {

	private static final long serialVersionUID = 1L;

	private boolean configured;
	private BigDecimal subTotal;
	private List<ReadableDeliveryOption> options = new ArrayList<>();

	public boolean isConfigured() {
		return configured;
	}

	public void setConfigured(boolean configured) {
		this.configured = configured;
	}

	public BigDecimal getSubTotal() {
		return subTotal;
	}

	public void setSubTotal(BigDecimal subTotal) {
		this.subTotal = subTotal;
	}

	public List<ReadableDeliveryOption> getOptions() {
		return options;
	}

	public void setOptions(List<ReadableDeliveryOption> options) {
		this.options = options;
	}
}
