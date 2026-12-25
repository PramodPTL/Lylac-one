package com.salesmanager.test.storefront.offer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.services.storefront.offer.OfferMath;

/**
 * Offer amounts (storefront plan §9.2): percent per line half up to paise, flat no more than the
 * eligible total, a cap shared in proportion with the last paise to the largest remainders, so the
 * lines always add up exactly.
 */
class OfferMathTest {

	private static List<BigDecimal> money(String... values) {
		return java.util.Arrays.stream(values).map(BigDecimal::new).toList();
	}

	@Test
	void percentIsWorkedOutPerLineAndRoundedHalfUp() {
		// 10% of 10.05 = 1.005 -> 1.01; 10% of 3.33 = 0.333 -> 0.33
		assertEquals(money("1.01", "0.33"), OfferMath.discounts(money("10.05", "3.33"), true, new BigDecimal("10"), null));
	}

	@Test
	void flatIsTheSmallerOfTheAmountAndTheEligibleTotal() {
		assertEquals(new BigDecimal("40.00"), OfferMath.sum(OfferMath.discounts(money("25.00", "15.00"), false, new BigDecimal("100"), null)));
		List<BigDecimal> flat = OfferMath.discounts(money("100.00", "50.00"), false, new BigDecimal("50"), null);
		assertEquals(money("33.33", "16.67"), flat);
		assertEquals(new BigDecimal("50.00"), OfferMath.sum(flat));
	}

	@Test
	void aCapIsSharedInProportionAndTheLinesAddUp() {
		// 20% of 300 is 60, capped at 50: shared 100:200 -> 16.67 + 33.33
		List<BigDecimal> capped = OfferMath.discounts(money("100.00", "200.00"), true, new BigDecimal("20"), new BigDecimal("50"));
		assertEquals(money("16.67", "33.33"), capped);
		// a cap above the discount changes nothing
		assertEquals(money("20.00", "40.00"),
				OfferMath.discounts(money("100.00", "200.00"), true, new BigDecimal("20"), new BigDecimal("500")));
	}

	@Test
	void equalRemaindersGoToTheLargerLineThenTheEarlierOne() {
		assertEquals(money("0.34", "0.33", "0.33"), OfferMath.share(money("1.00", "1.00", "1.00"), new BigDecimal("1.00")));
		assertEquals(money("0.01", "0.00"), OfferMath.share(money("1.00", "1.00"), new BigDecimal("0.01")));
	}

	@Test
	void linesAlwaysAddUpExactlyForAThousandRandomCarts() {
		Random random = new Random(20261225L);
		for (int cart = 0; cart < 1000; cart++) {
			int n = 1 + random.nextInt(8);
			List<BigDecimal> lines = new ArrayList<>();
			for (int i = 0; i < n; i++) {
				lines.add(BigDecimal.valueOf(1 + random.nextInt(500_000)).movePointLeft(2));
			}
			BigDecimal eligible = OfferMath.sum(lines);
			boolean percent = random.nextBoolean();
			BigDecimal value = percent ? BigDecimal.valueOf(1 + random.nextInt(90))
					: BigDecimal.valueOf(1 + random.nextInt(200_000)).movePointLeft(2);
			BigDecimal cap = random.nextBoolean() ? null : BigDecimal.valueOf(1 + random.nextInt(100_000)).movePointLeft(2);
			List<BigDecimal> discounts = OfferMath.discounts(lines, percent, value, cap);
			BigDecimal total = OfferMath.sum(discounts);

			assertEquals(n, discounts.size());
			for (int i = 0; i < n; i++) {
				assertTrue(discounts.get(i).signum() >= 0, "no negative line");
				assertTrue(discounts.get(i).compareTo(lines.get(i)) <= 0, "no line above its value");
				assertEquals(2, discounts.get(i).scale());
			}
			assertTrue(total.compareTo(eligible) <= 0, "never more than the eligible total");
			if (cap != null) {
				assertTrue(total.compareTo(cap) <= 0, "the cap holds");
			}
			if (!percent && (cap == null || cap.compareTo(value.min(eligible)) >= 0)) {
				assertEquals(value.min(eligible), total, "a flat amount is given exactly");
			}
			if (cap != null && OfferMath.sum(percent ? OfferMath.percent(lines, value) : OfferMath.share(lines, value.min(eligible))).compareTo(cap) > 0) {
				assertEquals(OfferMath.money(cap), total, "a capped discount adds up to the cap exactly");
			}
		}
	}
}
