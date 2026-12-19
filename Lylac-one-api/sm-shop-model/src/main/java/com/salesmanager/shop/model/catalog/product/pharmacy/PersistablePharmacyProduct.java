package com.salesmanager.shop.model.catalog.product.pharmacy;

/**
 * A product's pharmacy details as an admin saves them (ADR 0021). The whole set is replaced on
 * each save; a field left out is cleared.
 */
public class PersistablePharmacyProduct extends PharmacyDetails {

	private static final long serialVersionUID = 1L;
}
