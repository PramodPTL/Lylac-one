package com.salesmanager.test.business.merchant;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.services.merchant.StoreAvailability;
import com.salesmanager.core.business.services.merchant.StoreAvailability.Availability;

/** Every row of the shop availability table (ADR 0025). */
class StoreAvailabilityTest {

	@Test
	void deletedSuspendedAndDeletedStatusStoresAreHidden() {
		assertEquals(Optional.empty(), StoreAvailability.of("ACTIVE", true, true));
		assertEquals(Optional.empty(), StoreAvailability.of("SUSPENDED", false, true));
		assertEquals(Optional.empty(), StoreAvailability.of("suspended", false, false));
		assertEquals(Optional.empty(), StoreAvailability.of("Deleted", false, null));
	}

	@Test
	void anyOtherStatusIsUnavailableEvenWhenNotAccepting() {
		assertEquals(Optional.of(Availability.UNAVAILABLE), StoreAvailability.of("DISABLED", false, true));
		assertEquals(Optional.of(Availability.UNAVAILABLE), StoreAvailability.of("something-new", false, false));
	}

	@Test
	void aStoreNotTakingOrdersIsFlagged() {
		assertEquals(Optional.of(Availability.NOT_ACCEPTING_ORDERS), StoreAvailability.of(null, false, false));
		assertEquals(Optional.of(Availability.NOT_ACCEPTING_ORDERS), StoreAvailability.of("active", false, false));
	}

	@Test
	void otherwiseAStoreIsActive() {
		assertEquals(Optional.of(Availability.ACTIVE), StoreAvailability.of(null, false, null));
		assertEquals(Optional.of(Availability.ACTIVE), StoreAvailability.of("", false, true));
		assertEquals(Optional.of(Availability.ACTIVE), StoreAvailability.of("Active", false, true));
	}
}
