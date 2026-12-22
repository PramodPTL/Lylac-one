package com.lylac.erp.catalog.application;

import java.math.BigDecimal;

/**
 * Effective ERP view of a store product (D6): the global master's schedule, composition, HSN and
 * prescription flag when the product is linked, else the store's own pharmacy details.
 */
public record ProductInfo(Long productId, Integer storeId, String sku, String name, BigDecimal price,
		Integer v1Quantity, Long globalProductId, String hsnCode, BigDecimal gstRate, String drugSchedule,
		boolean prescriptionRequired, String composition, String baseUnit, boolean looseSaleAllowed, int reorderLevel) {

	/** Schedule H, H1 or X: the counter records prescription details (D18). */
	public boolean scheduledDrug() {
		return drugSchedule != null && (drugSchedule.equalsIgnoreCase("H") || drugSchedule.equalsIgnoreCase("H1")
				|| drugSchedule.equalsIgnoreCase("X"));
	}
}
