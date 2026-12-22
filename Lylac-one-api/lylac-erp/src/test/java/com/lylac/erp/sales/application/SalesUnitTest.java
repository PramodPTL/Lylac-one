package com.lylac.erp.sales.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

/** Money rules of phase 6 that need no database. */
class SalesUnitTest {

	@Test
	void returningALineInPiecesGivesBackExactlyItsValue() {
		BigDecimal taxable = new BigDecimal("28.13");
		int n = 3;
		BigDecimal sum = BigDecimal.ZERO;
		int[] pieces = { 1, 1, 1 };
		int from = 0;
		for (int q : pieces) {
			sum = sum.add(SalesReturnService.part(taxable, from, from + q, n));
			from += q;
		}
		assertEquals(0, taxable.compareTo(sum));
		assertEquals(0, new BigDecimal("9.38").compareTo(SalesReturnService.part(taxable, 0, 1, 3)));
		assertEquals(0, new BigDecimal("9.37").compareTo(SalesReturnService.part(taxable, 1, 2, 3)));
	}

	@Test
	void discountsAreWorkedOutToThePaise() {
		assertEquals(0, new BigDecimal("1.05").compareTo(SalesService.discountOf(new BigDecimal("10.50"), BigDecimal.TEN)));
		assertEquals(0, BigDecimal.ZERO.compareTo(SalesService.discountOf(new BigDecimal("10.50"), null)));
		assertEquals(0, new BigDecimal("0.33").compareTo(SalesService.discountOf(new BigDecimal("3.33"), BigDecimal.TEN)));
	}
}
