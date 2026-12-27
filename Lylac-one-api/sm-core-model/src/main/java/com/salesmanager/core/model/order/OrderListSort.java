package com.salesmanager.core.model.order;

/**
 * Lylac-One: the fields a store's order list may be sorted by (ADR 0050). The repository maps
 * each one to a fixed ORDER BY; nothing a caller sends reaches the query as text.
 */
public enum OrderListSort {
	/** Order number (the default, newest first). */
	ID,
	/** Date the order was placed. */
	DATE,
	/** Order total. */
	TOTAL,
	/** Order status. */
	STATUS,
	/** Billing name (last name, then first name). */
	CUSTOMER
}
