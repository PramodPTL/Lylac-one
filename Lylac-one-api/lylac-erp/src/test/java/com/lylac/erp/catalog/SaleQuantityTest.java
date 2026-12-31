package com.lylac.erp.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.lylac.erp.catalog.application.ProductInfo;
import com.lylac.erp.catalog.application.SaleQuantity;
import com.lylac.erp.catalog.domain.ProductUnit;

/** Pack units and part packs at the counter (ADR 0049). */
class SaleQuantityTest {

	private static final List<ProductUnit> PACKS = List.of(unit("BOX", 100, true), unit("PIECE", 1, true),
			unit("STRIP", 10, true), unit("CARTON", 1000, false));

	@Test
	void aPackIsTurnedIntoBaseUnits() {
		assertEquals(20, sold(false, PACKS, "STRIP", 2));
		assertEquals(300, sold(false, PACKS, " box ", 3));
		assertEquals(7, sold(true, PACKS, null, 7));
		assertEquals(7, sold(true, PACKS, "tablet", 7));
	}

	@Test
	void aPartPackNeedsLooseSaleAllowed() {
		assertEquals(20, sold(false, PACKS, null, 20), "whole packs counted in tablets");
		assertEquals("LOOSE_NOT_ALLOWED", refused(false, PACKS, null, 7));
		assertEquals("LOOSE_NOT_ALLOWED", refused(false, PACKS, "TABLET", 7));
		assertEquals("LOOSE_NOT_ALLOWED", refused(false, PACKS, "PIECE", 7), "another name for the smallest unit");
		assertEquals(7, sold(false, List.of(), null, 7), "a product without packs");
		assertEquals(7, sold(false, List.of(unit("CARTON", 1000, false)), null, 7), "a pack that is only bought");
	}

	@Test
	void whatCannotBeSoldIsRefused() {
		assertEquals("UNIT_NOT_SELLABLE", refused(true, PACKS, "CARTON", 1));
		assertEquals("UNIT_NOT_SELLABLE", refused(true, PACKS, "BOTTLE", 1));
		assertEquals("INVALID_QUANTITY", refused(true, PACKS, "STRIP", 0));
		assertEquals("INVALID_QUANTITY", refused(true, PACKS, "STRIP", Integer.MAX_VALUE));
	}

	@Test
	void theUnitAskedForIsKeptForTheInvoiceLine() {
		SaleQuantity strips = SaleQuantity.of(product(false), PACKS, " strip ", 2);
		assertEquals("STRIP", strips.unit(), "the saved code, as the pack row spells it");
		assertEquals(10, strips.factor());
		SaleQuantity loose = SaleQuantity.of(product(true), PACKS, null, 7);
		assertEquals("TABLET", loose.unit());
		assertEquals(1, loose.factor());
		SaleQuantity refused = SaleQuantity.of(product(true), PACKS, "CARTON", 1);
		assertNull(refused.unit());
	}

	@Test
	void aNewLineStartsInTheSmallestUnitThatMayBeSold() {
		assertEquals("TABLET", SaleQuantity.defaultUnit(product(true), PACKS));
		assertEquals("STRIP", SaleQuantity.defaultUnit(product(false), PACKS));
		assertEquals("TABLET", SaleQuantity.defaultUnit(product(false), List.of()));
	}

	private static int sold(boolean loose, List<ProductUnit> packs, String unit, int quantity) {
		SaleQuantity q = SaleQuantity.of(product(loose), packs, unit, quantity);
		assertNull(q.issue());
		return q.baseQuantity();
	}

	private static String refused(boolean loose, List<ProductUnit> packs, String unit, int quantity) {
		return SaleQuantity.of(product(loose), packs, unit, quantity).issue();
	}

	private static ProductInfo product(boolean loose) {
		return new ProductInfo(1L, 1, "DOLO", "Dolo 650", null, 0, null, null, null, null, false, null, "TABLET", loose, 0, 1,
				"TABLET", null, null);
	}

	private static ProductUnit unit(String code, int factor, boolean sellable) {
		ProductUnit u = new ProductUnit();
		u.setUnitCode(code);
		u.setFactor(factor);
		u.setSellable(sellable);
		return u;
	}
}
