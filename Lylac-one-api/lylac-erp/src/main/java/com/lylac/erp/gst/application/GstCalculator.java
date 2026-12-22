package com.lylac.erp.gst.application;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.lylac.erp.gst.domain.TaxSnapshot;

/**
 * GST on one line (plan V4.3). Rules built in (D17; to be confirmed by the owner's tax adviser):
 * <ul>
 * <li>supplier and place of supply in the same state (or a state not known): CGST and SGST, half the rate
 * each; two known, different states: IGST;</li>
 * <li>nil-rated and exempt lines carry no tax; a composition dealer charges none on its invoices;</li>
 * <li>an inclusive price (MRP) is split back into taxable value and tax: taxable = price × 100 / (100 + rate);</li>
 * <li>amounts round half up to the paisa per line; CGST is half the tax rounded and SGST the rest, so the
 * two always add up to the tax.</li>
 * </ul>
 */
public final class GstCalculator {

	public enum Mode { EXCLUSIVE, INCLUSIVE }

	/** What the calculation needs. {@code amount} is the line value after discount, before or with tax per {@code mode}. */
	public record Input(String hsnCode, BigDecimal amount, BigDecimal rate, BigDecimal cessRate, String category,
			String supplierState, String placeOfSupply, boolean compositionSupplier, Mode mode) {
	}

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private GstCalculator() {
	}

	public static TaxSnapshot calculate(Input in) {
		BigDecimal amount = money(in.amount());
		if (amount.signum() < 0) {
			throw new IllegalArgumentException("A line value cannot be negative");
		}
		BigDecimal rate = in.rate() == null ? BigDecimal.ZERO : in.rate();
		BigDecimal cessRate = in.cessRate() == null ? BigDecimal.ZERO : in.cessRate();
		String category = in.category() == null ? "TAXABLE" : in.category();
		if (in.compositionSupplier()) {
			return new TaxSnapshot(in.hsnCode(), amount, BigDecimal.ZERO, zero(), zero(), zero(), zero(), "COMPOSITION");
		}
		if (!"TAXABLE".equals(category) || (rate.signum() == 0 && cessRate.signum() == 0)) {
			return new TaxSnapshot(in.hsnCode(), amount, BigDecimal.ZERO, zero(), zero(), zero(), zero(),
					"TAXABLE".equals(category) ? "NIL" : category);
		}
		if (rate.signum() < 0 || rate.compareTo(HUNDRED) > 0 || cessRate.signum() < 0) {
			throw new IllegalArgumentException("A GST rate is between 0 and 100");
		}
		BigDecimal totalRate = rate.add(cessRate);
		BigDecimal taxable = in.mode() == Mode.INCLUSIVE
				? money(amount.multiply(HUNDRED).divide(HUNDRED.add(totalRate), 10, RoundingMode.HALF_UP))
				: amount;
		BigDecimal cess = money(taxable.multiply(cessRate).divide(HUNDRED, 10, RoundingMode.HALF_UP));
		BigDecimal gst;
		if (in.mode() == Mode.INCLUSIVE) {
			// the tax is what is left of the price, so taxable + tax is exactly the price paid
			gst = amount.subtract(taxable).subtract(cess);
		} else {
			gst = money(taxable.multiply(rate).divide(HUNDRED, 10, RoundingMode.HALF_UP));
		}
		// IGST only when both states are known and differ; a branch with no state set is treated as local
		boolean intra = in.supplierState() == null || in.placeOfSupply() == null
				|| in.supplierState().equals(in.placeOfSupply());
		if (intra) {
			BigDecimal cgst = money(gst.divide(BigDecimal.valueOf(2), 10, RoundingMode.HALF_UP));
			BigDecimal sgst = gst.subtract(cgst);
			return new TaxSnapshot(in.hsnCode(), taxable, rate, cgst, sgst, zero(), cess, "TAXABLE");
		}
		return new TaxSnapshot(in.hsnCode(), taxable, rate, zero(), zero(), gst, cess, "TAXABLE");
	}

	public static BigDecimal money(BigDecimal v) {
		return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
	}

	private static BigDecimal zero() {
		return BigDecimal.ZERO.setScale(2);
	}
}
