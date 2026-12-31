package com.lylac.erp.catalog.application;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.lylac.erp.common.error.ErpException;

/**
 * A quantity and its prices typed for one pack, turned into whole base units and prices for one base unit
 * (units plan, rules 3 and 4). Quantity, cost, MRP and selling price are always converted together, so a
 * strip's price is never kept beside a count of tablets.
 *
 * <p>MRP and selling price per base unit are rounded down to 4 decimals, so a whole pack from one batch never
 * bills above its MRP: a strip of 15 at 100.00 is 6.6666 a tablet, and 15 of them bill at 100.00. Cost keeps
 * the usual half-up rounding. A null price stays null.
 *
 * @param factor       base units in one pack (1 for the base unit itself)
 * @param quantity     whole base units
 * @param cost         cost of one base unit
 * @param mrp          MRP of one base unit
 * @param sellingPrice selling price of one base unit
 */
public record PackAmounts(int factor, int quantity, BigDecimal cost, BigDecimal mrp, BigDecimal sellingPrice) {

	/** Decimals kept for an amount per base unit. */
	public static final int SCALE = 4;

	/** {@code quantity} packs of {@code factor} base units, with the cost, MRP and selling price of one pack. */
	public static PackAmounts of(int factor, int quantity, BigDecimal packCost, BigDecimal packMrp,
			BigDecimal packSellingPrice) {
		return new PackAmounts(factor, baseQuantity(factor, quantity), cost(factor, packCost), price(factor, packMrp),
				price(factor, packSellingPrice));
	}

	/** Base units in {@code quantity} packs; 400 when the result does not fit. */
	public static int baseQuantity(int factor, int quantity) {
		if (factor < 1) {
			throw ErpException.invalid("A pack holds at least one base unit");
		}
		try {
			return Math.multiplyExact(quantity, factor);
		} catch (ArithmeticException e) {
			throw ErpException.invalid("Quantity is too large");
		}
	}

	/** The cost of one base unit, half up to 4 decimals. */
	public static BigDecimal cost(int factor, BigDecimal packCost) {
		return divide(packCost, factor, RoundingMode.HALF_UP);
	}

	/** The MRP or selling price of one base unit, rounded down to 4 decimals (rule 4). */
	public static BigDecimal price(int factor, BigDecimal packPrice) {
		return divide(packPrice, factor, RoundingMode.DOWN);
	}

	private static BigDecimal divide(BigDecimal amount, int factor, RoundingMode rounding) {
		if (amount == null) {
			return null;
		}
		if (factor < 1) {
			throw ErpException.invalid("A pack holds at least one base unit");
		}
		return amount.divide(BigDecimal.valueOf(factor), SCALE, rounding);
	}
}
