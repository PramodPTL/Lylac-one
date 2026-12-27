package com.salesmanager.core.model.customer;

/**
 * Lylac-One: the fields a store's customer list may be sorted by (ADR 0050). The repository maps
 * each one to a fixed ORDER BY.
 */
public enum CustomerListSort {
	/** Account number (the default, newest first). */
	ID,
	/** Billing last name, then first name. */
	NAME,
	/** E-mail address. */
	EMAIL,
	/** Date the account was created. */
	CREATED
}
