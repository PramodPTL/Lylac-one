package com.salesmanager.core.model.order.orderstatus;

public enum OrderStatus {
	
	ORDERED("ordered"),
	PROCESSED("processed"),
	/** The pharmacy's own staff are taking the order to the customer (ADR 0020). */
	OUT_FOR_DELIVERY("out for delivery"),
	/** The order is packed and waits at the pharmacy for the customer (ADR 0020). */
	READY_FOR_PICKUP("ready for pickup"),
	DELIVERED("delivered"),
	REFUNDED("refunded"),
	CANCELED("canceled"),
	;
	
	private String value;
	
	private OrderStatus(String value) {
		this.value = value;
	}
	
	public String getValue() {
		return value;
	}
}
