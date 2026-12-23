package com.salesmanager.shop.model.customer.notification;

import java.util.ArrayList;
import java.util.List;

import com.salesmanager.shop.model.entity.ReadableList;

/** A page of the customer's order status changes, newest first (customer frontend 5.2). */
public class ReadableOrderEventList extends ReadableList {

	private static final long serialVersionUID = 1L;

	private List<ReadableOrderEvent> items = new ArrayList<>();

	public List<ReadableOrderEvent> getItems() { return items; }
	public void setItems(List<ReadableOrderEvent> items) { this.items = items; }
}
