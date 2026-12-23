package com.salesmanager.shop.model.order.history;

import java.io.Serializable;

/**
 * One step an order reached, for the customer's order timeline (ADR 0020): the status name and
 * when the order reached it, as an ISO-8601 instant in UTC (for example 2026-12-18T10:15:30Z).
 * Staff notes are not included.
 */
public class ReadableOrderStep implements Serializable {

	private static final long serialVersionUID = 1L;

	private String status;
	private String date;
	/** True on the step of a cancel the customer made themselves (customer frontend 4.3); null otherwise. */
	private Boolean byCustomer;

	public Boolean getByCustomer() {
		return byCustomer;
	}

	public void setByCustomer(Boolean byCustomer) {
		this.byCustomer = byCustomer;
	}

	public ReadableOrderStep() {
	}

	public ReadableOrderStep(String status, String date) {
		this.status = status;
		this.date = date;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getDate() {
		return date;
	}

	public void setDate(String date) {
		this.date = date;
	}
}
