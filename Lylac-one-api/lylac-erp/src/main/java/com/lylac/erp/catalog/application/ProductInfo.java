package com.lylac.erp.catalog.application;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Effective ERP view of a store product (D6): the global master's schedule, composition, HSN and
 * prescription flag when the product is linked, else the store's own pharmacy details. {@code price} and
 * {@code v1Quantity} are the shop's, for one online unit ({@code onlineUnit} of {@code onlineFactor} base units,
 * ADR 0051). {@code contentQuantity} and {@code contentUnit} say what one base unit contains, such as 10 ML.
 */
public record ProductInfo(Long productId, Integer storeId, String sku, String name, BigDecimal price,
		Integer v1Quantity, Long globalProductId, String hsnCode, BigDecimal gstRate, String drugSchedule,
		boolean prescriptionRequired, String composition, String baseUnit, boolean looseSaleAllowed, int reorderLevel,
		int onlineFactor, String onlineUnit, BigDecimal contentQuantity, String contentUnit) {

	/** The shop price of one base unit; null when the product has no price. */
	public BigDecimal basePrice() {
		return price == null ? null : perBaseUnit(price, onlineFactor);
	}

	/** An amount for {@code baseUnits} units, for each of them, as batches and invoices keep prices. */
	public static BigDecimal perBaseUnit(BigDecimal amount, int baseUnits) {
		return baseUnits == 1 ? amount : amount.divide(BigDecimal.valueOf(baseUnits), 4, RoundingMode.HALF_UP);
	}

	/** Schedule H, H1 or X: the counter records prescription details (D18). */
	public boolean scheduledDrug() {
		return drugSchedule != null && (drugSchedule.equalsIgnoreCase("H") || drugSchedule.equalsIgnoreCase("H1")
				|| drugSchedule.equalsIgnoreCase("X"));
	}
}
