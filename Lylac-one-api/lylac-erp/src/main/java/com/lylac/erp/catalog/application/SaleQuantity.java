package com.lylac.erp.catalog.application;

import java.util.List;

import com.lylac.erp.catalog.domain.ProductUnit;
import com.lylac.erp.common.error.ErpException;

/**
 * A quantity asked for at the counter, in base units (ADR 0049), or the reason it cannot be sold. The
 * price preview shows the reason on the line; the sale throws it. {@code unit} and {@code factor} are the unit the
 * customer asked for and its base units, which the invoice line keeps (units plan, phase 4, ADR 0055).
 */
public record SaleQuantity(int baseQuantity, String issue, String message, String unit, int factor) {

	public static final String INVALID_QUANTITY = "INVALID_QUANTITY";
	public static final String UNIT_NOT_SELLABLE = "UNIT_NOT_SELLABLE";
	public static final String LOOSE_NOT_ALLOWED = "LOOSE_NOT_ALLOWED";

	/** {@code packs} are the product's pack units; no unit named means the base unit. */
	public static SaleQuantity of(ProductInfo p, List<ProductUnit> packs, String unit, int quantity) {
		if (quantity <= 0) {
			return refused(INVALID_QUANTITY, "Quantity of " + p.name() + " must be more than 0");
		}
		int factor = 1;
		String code = p.baseUnit();
		if (unit != null && !unit.isBlank() && !unit.trim().equalsIgnoreCase(p.baseUnit())) {
			ProductUnit pack = packs.stream().filter(u -> u.isSellable() && u.getUnitCode().equalsIgnoreCase(unit.trim()))
					.findFirst().orElse(null);
			if (pack == null) {
				return refused(UNIT_NOT_SELLABLE, p.name() + " is not sold by " + unit.trim());
			}
			factor = pack.getFactor();
			code = pack.getUnitCode();
		}
		long base = (long) quantity * factor;
		if (base > Integer.MAX_VALUE) {
			return refused(INVALID_QUANTITY, "Quantity of " + p.name() + " is too large");
		}
		List<ProductUnit> wholePacks = wholePacks(packs);
		if (factor == 1 && !p.looseSaleAllowed() && !wholePacks.isEmpty()
				&& wholePacks.stream().noneMatch(u -> base % u.getFactor() == 0)) {
			return refused(LOOSE_NOT_ALLOWED, "Loose sale of " + p.name() + " is not allowed; sell whole packs");
		}
		return new SaleQuantity((int) base, null, null, code, factor);
	}

	/** The unit a new bill line starts in: the base unit, or the smallest pack when packs may not be broken. */
	public static String defaultUnit(ProductInfo p, List<ProductUnit> packs) {
		return p.looseSaleAllowed() ? p.baseUnit()
				: wholePacks(packs).stream().map(ProductUnit::getUnitCode).findFirst().orElse(p.baseUnit());
	}

	public ErpException refusal() {
		return INVALID_QUANTITY.equals(issue) ? ErpException.invalid(message) : ErpException.conflict(issue, message);
	}

	private static List<ProductUnit> wholePacks(List<ProductUnit> packs) {
		return packs.stream().filter(u -> u.getFactor() > 1 && u.isSellable())
				.sorted(java.util.Comparator.comparingInt(ProductUnit::getFactor)).toList();
	}

	private static SaleQuantity refused(String issue, String message) {
		return new SaleQuantity(0, issue, message, null, 1);
	}
}
