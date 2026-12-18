package com.salesmanager.test.shipping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.services.shipping.delivery.StoreDeliveryPricing;
import com.salesmanager.core.business.services.shipping.delivery.StoreDeliveryPricing.Method;
import com.salesmanager.core.business.services.shipping.delivery.StoreDeliveryPricing.Problem;
import com.salesmanager.core.business.services.shipping.delivery.StoreDeliveryPricing.Quote;
import com.salesmanager.core.model.storefront.StoreDeliveryConfig;
import com.salesmanager.core.model.storefront.StoreDeliveryZone;

/** What delivery and pickup cost at a pharmacy, from its own settings (ADR 0020). */
class StoreDeliveryPricingTest {

	private static StoreDeliveryConfig store(String charge, String minimum, String freeAbove) {
		StoreDeliveryConfig config = new StoreDeliveryConfig();
		config.setDeliveryEnabled(true);
		config.setPickupEnabled(true);
		config.setDeliveryCharge(amount(charge));
		config.setMinimumOrderAmount(amount(minimum));
		config.setFreeDeliveryAbove(amount(freeAbove));
		config.setEstimatedDeliveryMin(30);
		config.setEstimatedDeliveryMax(60);
		return config;
	}

	private static StoreDeliveryZone zone(String name, String postalCode, String charge, String minimum,
			String freeAbove) {
		StoreDeliveryZone zone = new StoreDeliveryZone();
		zone.setZoneName(name);
		zone.setPostalCode(postalCode);
		zone.setDeliveryCharge(amount(charge));
		zone.setMinimumOrderAmount(amount(minimum));
		zone.setFreeDeliveryAbove(amount(freeAbove));
		return zone;
	}

	private static BigDecimal amount(String value) {
		return value == null ? null : new BigDecimal(value);
	}

	@Test
	void withoutZonesTheStoreChargeAppliesEverywhereUntilTheFreeAmount() {
		StoreDeliveryConfig config = store("40", "100", "500");

		Quote small = StoreDeliveryPricing.quote(config, List.of(), Method.DELIVERY, "110001", amount("250"));
		assertTrue(small.available());
		assertEquals(0, small.charge().compareTo(amount("40")));
		assertEquals(30, small.estimatedMinutesMin());

		Quote big = StoreDeliveryPricing.quote(config, List.of(), Method.DELIVERY, null, amount("500"));
		assertTrue(big.free());
	}

	@Test
	void anOrderBelowTheMinimumIsRefusedWithTheMinimum() {
		Quote quote = StoreDeliveryPricing.quote(store("40", "100", null), List.of(), Method.DELIVERY, "560001",
				amount("99.99"));
		assertEquals(Problem.BELOW_MINIMUM, quote.problem());
		assertEquals(0, quote.minimumOrder().compareTo(amount("100")));
	}

	@Test
	void aZoneMatchesByPinCodeAndReplacesTheStoreAmounts() {
		StoreDeliveryConfig config = store("40", "100", "500");
		List<StoreDeliveryZone> zones = List.of(zone("Indiranagar", "560 038", "25", null, "300"),
				zone("Whitefield", "560066", null, "200", null));

		Quote near = StoreDeliveryPricing.quote(config, zones, Method.DELIVERY, "560038", amount("150"));
		assertTrue(near.available());
		assertEquals("Indiranagar", near.zoneName());
		assertEquals(0, near.charge().compareTo(amount("25")));
		assertTrue(StoreDeliveryPricing.quote(config, zones, Method.DELIVERY, "560038", amount("300")).free());

		// The zone leaves the charge to the store and sets a higher minimum.
		Quote far = StoreDeliveryPricing.quote(config, zones, Method.DELIVERY, "560066", amount("150"));
		assertEquals(Problem.BELOW_MINIMUM, far.problem());
		Quote farEnough = StoreDeliveryPricing.quote(config, zones, Method.DELIVERY, "560066", amount("200"));
		assertEquals(0, farEnough.charge().compareTo(amount("40")));
	}

	@Test
	void withZonesAPinCodeOutsideThemOrNoPinCodeIsRefused() {
		StoreDeliveryConfig config = store("40", null, null);
		StoreDeliveryZone closed = zone("Old area", "560001", "10", null, null);
		closed.setActive(false);
		List<StoreDeliveryZone> zones = List.of(zone("Indiranagar", "560038", "25", null, null), closed);

		assertEquals(Problem.OUTSIDE_AREA,
				StoreDeliveryPricing.quote(config, zones, Method.DELIVERY, "560001", amount("100")).problem());
		assertEquals(Problem.POSTAL_CODE_NEEDED,
				StoreDeliveryPricing.quote(config, zones, Method.DELIVERY, " ", amount("100")).problem());
	}

	@Test
	void pickupIsFreeWhenOfferedAndDeliveryCanBeTurnedOff() {
		StoreDeliveryConfig config = store("40", "1000", null);
		config.setDeliveryEnabled(false);

		Quote pickup = StoreDeliveryPricing.quote(config, List.of(), Method.PICKUP, null, amount("10"));
		assertTrue(pickup.free());
		assertNull(pickup.minimumOrder());
		assertEquals(Problem.NO_DELIVERY,
				StoreDeliveryPricing.quote(config, List.of(), Method.DELIVERY, "560001", amount("10")).problem());

		config.setPickupEnabled(false);
		Quote none = StoreDeliveryPricing.quote(config, List.of(), Method.PICKUP, null, amount("10"));
		assertEquals(Problem.NO_PICKUP, none.problem());
		assertFalse(none.free());
	}

	@Test
	void theMethodDefaultsToDeliveryAndRejectsOtherValues() {
		assertEquals(Method.DELIVERY, Method.parse(null).orElseThrow());
		assertEquals(Method.PICKUP, Method.parse(" pickup ").orElseThrow());
		assertTrue(Method.parse("DRONE").isEmpty());
	}
}
