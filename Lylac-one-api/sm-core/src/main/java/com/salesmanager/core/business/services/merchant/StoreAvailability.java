package com.salesmanager.core.business.services.merchant;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;

import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * Whether customers are shown a store, and how (ADR 0025). The one place for this rule: a later
 * store lifecycle feature replaces this class only. Nothing writes {@code status} or
 * {@code deletedAt} today, so every store is ACTIVE or NOT_ACCEPTING_ORDERS.
 */
public final class StoreAvailability {

	public enum Availability {
		ACTIVE, NOT_ACCEPTING_ORDERS, UNAVAILABLE
	}

	/** Upper-case statuses of stores that are not shown; also a query parameter. */
	public static final Set<String> HIDDEN_STATUSES = Set.of("SUSPENDED", "DELETED");

	private static final String ACTIVE_STATUS = "ACTIVE";

	private StoreAvailability() {
	}

	/** How to show a store, or empty when it is hidden. */
	public static Optional<Availability> of(String status, boolean deleted, Boolean acceptingOrders) {
		String value = StringUtils.trimToNull(status);
		String upper = value == null ? null : value.toUpperCase(Locale.ROOT);
		if (deleted || (upper != null && HIDDEN_STATUSES.contains(upper))) {
			return Optional.empty();
		}
		if (upper != null && !ACTIVE_STATUS.equals(upper)) {
			return Optional.of(Availability.UNAVAILABLE);
		}
		return Optional.of(Boolean.FALSE.equals(acceptingOrders) ? Availability.NOT_ACCEPTING_ORDERS
				: Availability.ACTIVE);
	}

	public static Optional<Availability> of(MerchantStore store) {
		return of(store.getStatus(), store.getDeletedAt() != null, store.getAcceptingOrders());
	}
}
