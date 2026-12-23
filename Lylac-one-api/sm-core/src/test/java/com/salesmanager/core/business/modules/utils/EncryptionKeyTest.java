package com.salesmanager.core.business.modules.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class EncryptionKeyTest {

	@Test
	void aProperKeyIsUsedAsIs() {
		assertEquals("0123456789abcdef", EncryptionKey.resolve("0123456789abcdef", false));
	}

	@Test
	void outsideDevAMissingOrWrongSizedKeyStopsTheStart() {
		assertThrows(IllegalStateException.class, () -> EncryptionKey.resolve("", false));
		assertThrows(IllegalStateException.class, () -> EncryptionKey.resolve("too-short", false));
	}

	@Test
	void devFallsBackToTheLocalKey() {
		assertEquals(16, EncryptionKey.resolve("", true).length());
	}
}
