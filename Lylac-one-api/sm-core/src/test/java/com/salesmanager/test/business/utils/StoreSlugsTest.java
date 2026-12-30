package com.salesmanager.test.business.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.utils.StoreSlugs;

class StoreSlugsTest {

	@Test
	void acceptsLowerCaseLettersDigitsAndSingleHyphens() {
		assertTrue(StoreSlugs.isValid("rajaram-medical"));
		assertTrue(StoreSlugs.isValid("store24"));
		assertTrue(StoreSlugs.isValid("ab"));
	}

	@Test
	void refusesBadFormats() {
		assertFalse(StoreSlugs.isValid("a"));
		assertFalse(StoreSlugs.isValid("Rajaram"));
		assertFalse(StoreSlugs.isValid("raja ram"));
		assertFalse(StoreSlugs.isValid("raja--ram"));
		assertFalse(StoreSlugs.isValid("-raja"));
		assertFalse(StoreSlugs.isValid("raja-"));
		assertFalse(StoreSlugs.isValid("x".repeat(61)));
		assertFalse(StoreSlugs.isValid(null));
	}

	@Test
	void refusesReservedWords() {
		for (String word : StoreSlugs.RESERVED) {
			assertFalse(StoreSlugs.isValid(word), word);
		}
	}

	@Test
	void normalizesTrimAndCase() {
		assertEquals("raja-ram", StoreSlugs.normalize("  Raja-Ram "));
		assertNull(StoreSlugs.normalize("  "));
	}

	@Test
	void buildsAValidSlugFromAnyCode() {
		assertEquals("default", StoreSlugs.fromCode("DEFAULT"));
		assertEquals("raja-ram-01", StoreSlugs.fromCode("RAJA_RAM__01"));
		assertEquals("cart-store", StoreSlugs.fromCode("CART"));
		assertEquals("customer-store", StoreSlugs.fromCode("CUSTOMER")); // the reset page lives under /customer
		assertEquals("about-store", StoreSlugs.fromCode("ABOUT")); // Lylac-One's own page (ADR 0053)
		assertEquals("for-pharmacies-store", StoreSlugs.fromCode("FOR_PHARMACIES"));
		assertEquals("store-x", StoreSlugs.fromCode("X"));
		assertEquals("store-store", StoreSlugs.fromCode("__")); // "store" is reserved
		assertEquals(60, StoreSlugs.fromCode("A".repeat(80)).length());
		for (String code : new String[] { "DEFAULT", "a_b", "X", "__", "API", "Z".repeat(90) }) {
			assertTrue(StoreSlugs.isValid(StoreSlugs.fromCode(code)), code);
		}
	}
}
