package com.lylac.erp.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.lylac.erp.catalog.application.OnlineUnit;
import com.lylac.erp.catalog.application.PackAmounts;
import com.lylac.erp.catalog.domain.ProductUnit;
import com.lylac.erp.common.error.ErpException;

/** Quantity and prices typed for a pack, turned into base units together (units plan, rules 3 and 4). */
class PackAmountsTest {

	@Test
	void tenStripsOfTwelveAreTabletsAtTabletPrices() {
		// worked example "Buy strips": 10 STRIP of 12, cost 84, MRP 120
		PackAmounts a = PackAmounts.of(12, 10, new BigDecimal("84"), new BigDecimal("120"), new BigDecimal("120"));
		assertEquals(120, a.quantity());
		assertEquals(0, new BigDecimal("7.00").compareTo(a.cost()));
		assertEquals(0, new BigDecimal("10.00").compareTo(a.mrp()));
		assertEquals(0, new BigDecimal("10.00").compareTo(a.sellingPrice()));
	}

	@Test
	void anUnevenStripPriceIsRoundedDownAndTheStripStillBillsAtItsMrp() {
		// worked example "Uneven price": strip of 15 at 100
		PackAmounts a = PackAmounts.of(15, 1, new BigDecimal("80"), new BigDecimal("100"), new BigDecimal("100"));
		assertEquals(new BigDecimal("6.6666"), a.mrp());
		assertEquals(new BigDecimal("6.6666"), a.sellingPrice());
		assertEquals(new BigDecimal("5.3333"), a.cost());
		assertEquals(new BigDecimal("100.00"), line(a.sellingPrice(), 15));
		// cost keeps the usual rounding: 2/3 of a rupee is 0.6667
		assertEquals(new BigDecimal("0.6667"), PackAmounts.cost(3, new BigDecimal("2")));
		assertEquals(new BigDecimal("0.6666"), PackAmounts.price(3, new BigDecimal("2")));
	}

	@Test
	void aBoxOfTenStripsIsOneHundredAndTwentyTablets() {
		PackAmounts box = PackAmounts.of(120, 2, new BigDecimal("1000"), new BigDecimal("1440"), null);
		assertEquals(240, box.quantity());
		assertEquals(new BigDecimal("8.3333"), box.cost());
		assertEquals(new BigDecimal("12.0000"), box.mrp());
		assertNull(box.sellingPrice(), "a price that is not given stays empty");
	}

	@Test
	void aWholePackFromOneBatchNeverBillsAboveItsMrp() {
		for (int factor = 1; factor <= 200; factor++) {
			for (int paise = 1; paise <= 50_000; paise += 97) {
				BigDecimal mrp = BigDecimal.valueOf(paise, 2);
				BigDecimal each = PackAmounts.price(factor, mrp);
				assertTrue(line(each, factor).compareTo(mrp) <= 0, mrp + " for " + factor + " billed " + line(each, factor));
			}
		}
	}

	@Test
	void theBaseUnitItselfIsUnchanged() {
		PackAmounts a = PackAmounts.of(1, 7, new BigDecimal("3.25"), new BigDecimal("5"), new BigDecimal("4.5"));
		assertEquals(7, a.quantity());
		assertEquals(0, new BigDecimal("3.25").compareTo(a.cost()));
		assertEquals(0, new BigDecimal("4.5").compareTo(a.sellingPrice()));
	}

	@Test
	void aQuantityTooLargeOrAnEmptyPackIsRefused() {
		ErpException tooMany = assertThrows(ErpException.class, () -> PackAmounts.baseQuantity(1_000, Integer.MAX_VALUE));
		assertEquals(400, tooMany.getStatus().value());
		assertThrows(ErpException.class, () -> PackAmounts.of(0, 1, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE));
	}

	@Test
	void theOnlineUnitIsTheStripElseTheSmallestSellablePackElseTheBaseUnit() {
		assertEquals(new OnlineUnit("TABLET", 1), OnlineUnit.of("TABLET", List.of()));
		assertEquals(new OnlineUnit("TABLET", 1), OnlineUnit.of("TABLET", List.of(unit("TABLET", 1, true))));
		assertEquals(new OnlineUnit("TABLET", 1), OnlineUnit.of("TABLET", List.of(unit("STRIP", 10, false))));
		assertEquals(new OnlineUnit("STRIP", 10),
				OnlineUnit.of("TABLET", List.of(unit("BOX", 100, true), unit("STRIP", 10, true), unit("PAIR", 2, true))));
		assertEquals(new OnlineUnit("PAIR", 2), OnlineUnit.of("TABLET", List.of(unit("BOX", 100, true), unit("PAIR", 2, true))));
	}

	/** A line bills its quantity at the saved price, rounded to the paisa once. */
	private static BigDecimal line(BigDecimal each, int quantity) {
		return each.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
	}

	private static ProductUnit unit(String code, int factor, boolean sellable) {
		ProductUnit u = new ProductUnit();
		u.setUnitCode(code);
		u.setFactor(factor);
		u.setSellable(sellable);
		return u;
	}
}
