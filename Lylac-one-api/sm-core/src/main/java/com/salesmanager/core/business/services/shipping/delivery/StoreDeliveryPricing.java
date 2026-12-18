package com.salesmanager.core.business.services.shipping.delivery;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;

import com.salesmanager.core.model.storefront.StoreDeliveryConfig;
import com.salesmanager.core.model.storefront.StoreDeliveryZone;

/**
 * What delivery or pickup costs at one pharmacy (ADR 0020), worked out from the store's own
 * delivery settings and delivery zones, with no outside service.
 *
 * <ul>
 * <li>A store with no delivery settings is not priced here: checkout works as it did before.</li>
 * <li>Pickup is free when the store offers it.</li>
 * <li>Delivery needs the store to deliver. When the store lists active zones with a PIN code, the
 * customer's PIN code must match one, and that zone's charge, minimum and free-above amounts
 * replace the store's where the zone sets them. With no such zones the store's own amounts apply
 * everywhere.</li>
 * <li>An order below the minimum is refused; at or above the free-above amount the charge is
 * zero.</li>
 * </ul>
 *
 * The store's delivery radius is not used: it needs the customer's location on a map, which
 * would need a geocoding service.
 */
public final class StoreDeliveryPricing {

	private StoreDeliveryPricing() {
	}

	public enum Method {
		DELIVERY, PICKUP;

		/** DELIVERY when the value is blank; empty when it is not a method. */
		public static Optional<Method> parse(String value) {
			if (value == null || value.isBlank()) {
				return Optional.of(DELIVERY);
			}
			try {
				return Optional.of(valueOf(value.trim().toUpperCase(Locale.ROOT)));
			} catch (IllegalArgumentException e) {
				return Optional.empty();
			}
		}
	}

	/** Why a method cannot be used for this order. */
	public enum Problem {
		NO_PICKUP, NO_DELIVERY, POSTAL_CODE_NEEDED, OUTSIDE_AREA, BELOW_MINIMUM
	}

	/**
	 * The price of one method for one order. {@code charge} is zero for pickup and for free delivery;
	 * {@code minimumOrder} is set when the problem is {@link Problem#BELOW_MINIMUM}.
	 */
	public record Quote(Method method, Problem problem, BigDecimal charge, BigDecimal minimumOrder,
			BigDecimal freeDeliveryAbove, Integer estimatedMinutesMin, Integer estimatedMinutesMax, String zoneName) {

		public boolean available() {
			return problem == null;
		}

		public boolean free() {
			return available() && charge.signum() == 0;
		}
	}

	/** True when the store has delivery settings, so its orders are priced here. */
	public static boolean configured(StoreDeliveryConfig config) {
		return config != null;
	}

	public static Quote quote(StoreDeliveryConfig config, Collection<StoreDeliveryZone> zones, Method method,
			String postalCode, BigDecimal subTotal) {
		if (config == null) {
			throw new IllegalArgumentException("The store has no delivery settings");
		}
		BigDecimal amount = subTotal == null ? BigDecimal.ZERO : subTotal;

		if (method == Method.PICKUP) {
			Problem problem = config.isPickupEnabled() ? null : Problem.NO_PICKUP;
			return new Quote(method, problem, BigDecimal.ZERO, null, null, null, null, null);
		}

		if (!config.isDeliveryEnabled()) {
			return refused(Problem.NO_DELIVERY, null);
		}

		StoreDeliveryZone zone = null;
		boolean zoned = zones != null && zones.stream().anyMatch(StoreDeliveryPricing::listsPostalCode);
		if (zoned) {
			String wanted = normalise(postalCode);
			if (wanted.isEmpty()) {
				return refused(Problem.POSTAL_CODE_NEEDED, null);
			}
			zone = zones.stream()
					.filter(StoreDeliveryPricing::listsPostalCode)
					.filter(z -> normalise(z.getPostalCode()).equals(wanted))
					.findFirst()
					.orElse(null);
			if (zone == null) {
				return refused(Problem.OUTSIDE_AREA, null);
			}
		}

		BigDecimal charge = first(zone == null ? null : zone.getDeliveryCharge(), config.getDeliveryCharge());
		BigDecimal minimum = first(zone == null ? null : zone.getMinimumOrderAmount(), config.getMinimumOrderAmount());
		BigDecimal freeAbove = first(zone == null ? null : zone.getFreeDeliveryAbove(), config.getFreeDeliveryAbove());
		Integer etaMin = zone != null && zone.getEstimatedDeliveryMin() != null ? zone.getEstimatedDeliveryMin()
				: config.getEstimatedDeliveryMin();
		Integer etaMax = zone != null && zone.getEstimatedDeliveryMax() != null ? zone.getEstimatedDeliveryMax()
				: config.getEstimatedDeliveryMax();
		String zoneName = zone == null ? null : zone.getZoneName();

		if (minimum != null && amount.compareTo(minimum) < 0) {
			return new Quote(Method.DELIVERY, Problem.BELOW_MINIMUM, BigDecimal.ZERO, minimum, freeAbove, etaMin,
					etaMax, zoneName);
		}

		BigDecimal due = charge == null || charge.signum() < 0 ? BigDecimal.ZERO : charge;
		if (freeAbove != null && amount.compareTo(freeAbove) >= 0) {
			due = BigDecimal.ZERO;
		}
		return new Quote(Method.DELIVERY, null, due, minimum, freeAbove, etaMin, etaMax, zoneName);
	}

	private static Quote refused(Problem problem, BigDecimal minimum) {
		return new Quote(Method.DELIVERY, problem, BigDecimal.ZERO, minimum, null, null, null, null);
	}

	private static boolean listsPostalCode(StoreDeliveryZone zone) {
		return zone != null && zone.isActive() && !normalise(zone.getPostalCode()).isEmpty();
	}

	/** PIN codes compare without spaces and case, so "560 001" matches "560001". */
	static String normalise(String postalCode) {
		return postalCode == null ? "" : postalCode.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
	}

	private static BigDecimal first(BigDecimal zoneValue, BigDecimal storeValue) {
		return zoneValue != null ? zoneValue : storeValue;
	}
}
