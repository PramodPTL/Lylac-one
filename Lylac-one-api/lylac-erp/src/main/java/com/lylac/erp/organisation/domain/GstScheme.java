package com.lylac.erp.organisation.domain;

/** GST registration type of a business (decision D17). */
public enum GstScheme {
	/** Charges GST on invoices and claims input tax. */
	REGULAR,
	/** Composition scheme: no GST on invoices, no input tax credit. */
	COMPOSITION,
	/** Not registered for GST. */
	UNREGISTERED
}
