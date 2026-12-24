package com.salesmanager.shop.model.order;

import java.io.Serializable;

/**
 * A tax document of the customer's own order (customer frontend Phase 4, 4.2): whether it can be
 * downloaded now, and its number and issue date (ISO-8601 day) when it can. No document id is
 * exposed; the download routes take the order id.
 */
public class ReadableOrderDocument implements Serializable {

	private static final long serialVersionUID = 1L;

	private boolean available;
	private String number;
	private String date;

	public ReadableOrderDocument() {
	}

	public ReadableOrderDocument(boolean available, String number, String date) {
		this.available = available;
		this.number = number;
		this.date = date;
	}

	public boolean isAvailable() {
		return available;
	}

	public void setAvailable(boolean available) {
		this.available = available;
	}

	public String getNumber() {
		return number;
	}

	public void setNumber(String number) {
		this.number = number;
	}

	public String getDate() {
		return date;
	}

	public void setDate(String date) {
		this.date = date;
	}
}
