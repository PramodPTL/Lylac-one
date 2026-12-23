package com.salesmanager.shop.store.api.v1.order;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The file name of a downloaded invoice or credit note carries no path or header characters (customer frontend 4.2). */
class OrderDocumentFileNameTest {

	@Test
	void keepsOnlyLettersDigitsDashesAndUnderscores() {
		assertEquals("SI-2026-27-000123", OrderApi.safeFileName("SI/2026-27/000123"));
		assertEquals("a-b", OrderApi.safeFileName("../a\\b\r\n"));
		assertEquals("document", OrderApi.safeFileName("///"));
		assertEquals("document", OrderApi.safeFileName(null));
		assertEquals(60, OrderApi.safeFileName("x".repeat(100)).length());
	}
}
