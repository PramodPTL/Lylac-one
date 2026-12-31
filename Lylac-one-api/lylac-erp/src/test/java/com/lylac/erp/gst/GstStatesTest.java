package com.lylac.erp.gst;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.lylac.erp.gst.domain.GstStates;

/** GST fix plan phase 1 (S1): how an address's state becomes a GST state code. */
class GstStatesTest {

	@Test
	void zoneCodesNamesAndShortCodesGiveTheSameState() {
		assertEquals(Optional.of("08"), GstStates.codeOf("Rajasthan"));
		assertEquals(Optional.of("08"), GstStates.codeOf("RJ"));
		assertEquals(Optional.of("08"), GstStates.codeOf(" rajasthan "));
		assertEquals(Optional.of("33"), GstStates.codeOf("TamilNadu"));
		assertEquals(Optional.of("33"), GstStates.codeOf("Tamil Nadu"));
		assertEquals(Optional.of("24"), GstStates.codeOf("GJ"));
		assertEquals(Optional.of("07"), GstStates.codeOf("New Delhi"));
		assertEquals(Optional.of("35"), GstStates.codeOf("Andaman & Nicobar Islands"));
		assertEquals(Optional.of("37"), GstStates.codeOf("Andhra Pradesh"));
		assertEquals(Optional.of("36"), GstStates.codeOf("Telangana"));
	}

	@Test
	void twoDigitsAreAcceptedOnlyForAKnownState() {
		assertEquals(Optional.of("27"), GstStates.codeOf("27"));
		assertEquals(Optional.empty(), GstStates.codeOf("28"), "the old Andhra Pradesh code is not a state now");
		assertEquals(Optional.empty(), GstStates.codeOf("99"));
	}

	@Test
	void anythingElseIsNotAState() {
		assertEquals(Optional.empty(), GstStates.codeOf(null));
		assertEquals(Optional.empty(), GstStates.codeOf(""));
		assertEquals(Optional.empty(), GstStates.codeOf("Atlantis"));
		assertEquals(Optional.empty(), GstStates.codeOf("California"));
	}

	@Test
	void namesForPrinting() {
		assertEquals("Rajasthan", GstStates.nameOf("08"));
		assertEquals("Gujarat", GstStates.nameOf("24"));
		assertEquals("77", GstStates.nameOf("77"));
		assertTrue(GstStates.isKnown("24"));
		assertFalse(GstStates.isKnown("25"));
	}
}
