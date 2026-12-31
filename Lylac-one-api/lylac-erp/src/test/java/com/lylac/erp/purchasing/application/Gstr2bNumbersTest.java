package com.lylac.erp.purchasing.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

/** GST fix plan phase 8: how bill numbers from a GSTR-2B file are compared with the books. */
class Gstr2bNumbersTest {

	@Test
	void numbersCompareWithoutCaseSpacesOrPunctuation() {
		assertEquals(Gstr2bService.number("mp-0001"), Gstr2bService.number("MP 0001"));
		assertNotEquals(Gstr2bService.number("MP/1"), Gstr2bService.number("MP-0001"));
	}

	@Test
	void aLooseNumberDropsLeadingZerosSoTheBillIsANearMatch() {
		assertEquals(Gstr2bService.loose("MP/2"), Gstr2bService.loose("MP-0002"));
		assertEquals("INV2026105", Gstr2bService.loose("INV/2026/0105"));
		assertEquals("12", Gstr2bService.digits("MP-0012"));
		assertEquals("", Gstr2bService.digits("MP"));
	}
}
