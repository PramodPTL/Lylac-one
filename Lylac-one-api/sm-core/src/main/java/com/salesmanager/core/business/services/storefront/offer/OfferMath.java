package com.salesmanager.core.business.services.storefront.offer;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The offer arithmetic (storefront plan §9.2), on paise, with no database: percent per line
 * rounded half up; flat as the smaller of the amount and the eligible total; a maximum that caps
 * the sum. A flat amount and a capped sum are shared across the lines in proportion to their
 * values, the last paise going to the largest remainders, so the lines always add up exactly.
 */
public final class OfferMath {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private OfferMath() {
	}

	/** Each eligible line's discount for a percent offer, before any cap. */
	public static List<BigDecimal> percent(List<BigDecimal> lineValues, BigDecimal percent) {
		List<BigDecimal> out = new ArrayList<>(lineValues.size());
		for (BigDecimal value : lineValues) {
			out.add(money(value.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP)));
		}
		return out;
	}

	/** Shares {@code amount} across the lines in proportion to their values; the shares add up to it exactly. */
	public static List<BigDecimal> share(List<BigDecimal> lineValues, BigDecimal amount) {
		int n = lineValues.size();
		List<BigDecimal> out = new ArrayList<>(n);
		BigDecimal total = sum(lineValues);
		if (n == 0 || total.signum() == 0 || amount.signum() <= 0) {
			lineValues.forEach(v -> out.add(BigDecimal.ZERO.setScale(2)));
			return out;
		}
		long paise = amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
		long[] whole = new long[n];
		BigDecimal[] remainder = new BigDecimal[n];
		long given = 0;
		for (int i = 0; i < n; i++) {
			BigDecimal exact = lineValues.get(i).multiply(BigDecimal.valueOf(paise)).divide(total, 10, RoundingMode.DOWN);
			whole[i] = exact.setScale(0, RoundingMode.DOWN).longValueExact();
			remainder[i] = exact.subtract(BigDecimal.valueOf(whole[i]));
			given += whole[i];
		}
		List<Integer> order = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			order.add(i);
		}
		// largest remainder first; equal remainders go to the larger line, then the earlier one
		order.sort(Comparator.<Integer, BigDecimal>comparing(i -> remainder[i]).reversed()
				.thenComparing(Comparator.<Integer, BigDecimal>comparing(lineValues::get).reversed())
				.thenComparing(Comparator.naturalOrder()));
		for (int k = 0; given < paise; k = (k + 1) % n) {
			whole[order.get(k)]++;
			given++;
		}
		for (int i = 0; i < n; i++) {
			out.add(BigDecimal.valueOf(whole[i]).movePointLeft(2));
		}
		return out;
	}

	/**
	 * Each eligible line's discount: percent or flat, then capped. Never more than a line's value,
	 * and the sum never more than the eligible total.
	 */
	public static List<BigDecimal> discounts(List<BigDecimal> lineValues, boolean percent, BigDecimal value,
			BigDecimal maxDiscount) {
		BigDecimal eligible = sum(lineValues);
		List<BigDecimal> lines = percent ? percent(lineValues, value) : share(lineValues, value.min(eligible));
		BigDecimal total = sum(lines);
		if (maxDiscount != null && total.compareTo(maxDiscount) > 0) {
			lines = share(lineValues, maxDiscount);
		}
		return lines;
	}

	public static BigDecimal sum(List<BigDecimal> values) {
		BigDecimal total = BigDecimal.ZERO.setScale(2);
		for (BigDecimal v : values) {
			total = total.add(v);
		}
		return money(total);
	}

	public static BigDecimal money(BigDecimal value) {
		return value.setScale(2, RoundingMode.HALF_UP);
	}
}
