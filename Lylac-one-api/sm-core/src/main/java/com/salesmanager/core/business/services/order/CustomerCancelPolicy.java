package com.salesmanager.core.business.services.order;

import java.util.Arrays;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;

import com.salesmanager.core.model.order.orderstatus.OrderStatus;

/**
 * When a customer may cancel their own order, and what they may say (customer frontend Phase 4,
 * 4.3). Decided D6: only while the order is still placed ({@code ORDERED}), before the pharmacy
 * starts preparing it. Decided D8: an optional reason from a short list, with a short note for
 * "another reason"; the store is e-mailed. Staff use {@link OrderStatusFlow} as before.
 */
public final class CustomerCancelPolicy {

	/** The step's reason code starts with this, so the customer's timeline can say "Cancelled by you". */
	public static final String REASON_PREFIX = "CUSTOMER_";

	/** The longest note a customer may add. */
	public static final int NOTE_MAX = 200;

	public enum Reason {
		ORDERED_BY_MISTAKE("Ordered by mistake"),
		CHANGED_MIND("Changed their mind"),
		DELIVERY_TOO_SLOW("It would take too long"),
		FOUND_ELSEWHERE("Found it elsewhere"),
		OTHER("Another reason");

		private final String label;

		Reason(String label) {
			this.label = label;
		}

		/** In words for the pharmacy's staff. */
		public String label() {
			return label;
		}
	}

	private CustomerCancelPolicy() {
	}

	/** True only while the order is placed and its steps allow a cancel. */
	public static boolean canCancel(OrderStatus status) {
		return status == OrderStatus.ORDERED && OrderStatusFlow.allowed(status, OrderStatus.CANCELED);
	}

	/**
	 * The reason for a code: empty for no reason (it is optional).
	 *
	 * @throws IllegalArgumentException for a code that is not on the list
	 */
	public static Optional<Reason> reason(String code) {
		if (StringUtils.isBlank(code)) {
			return Optional.empty();
		}
		String clean = code.trim().toUpperCase();
		return Optional.of(Arrays.stream(Reason.values()).filter(r -> r.name().equals(clean)).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Unknown cancel reason " + code)));
	}

	/**
	 * The note, trimmed; kept only with {@link Reason#OTHER}.
	 *
	 * @throws IllegalArgumentException when it is longer than {@link #NOTE_MAX}
	 */
	public static String note(Optional<Reason> reason, String note) {
		String clean = StringUtils.trimToNull(note);
		if (clean != null && clean.length() > NOTE_MAX) {
			throw new IllegalArgumentException("The note may be at most " + NOTE_MAX + " characters");
		}
		return reason.orElse(null) == Reason.OTHER ? clean : null;
	}

	/** The history step's reason code: CUSTOMER_ and the reason, or CUSTOMER_NONE. */
	public static String reasonCode(Optional<Reason> reason) {
		return REASON_PREFIX + reason.map(Enum::name).orElse("NONE");
	}

	/** True when a history step's reason code says the customer cancelled. */
	public static boolean byCustomer(String reasonCode) {
		return reasonCode != null && reasonCode.startsWith(REASON_PREFIX);
	}

	/** The staff comment of the step: who cancelled, the reason and the note. */
	public static String comment(Optional<Reason> reason, String note) {
		StringBuilder text = new StringBuilder("Cancelled by the customer");
		reason.ifPresent(r -> text.append(": ").append(r.label()));
		if (note != null) {
			text.append(" (").append(note).append(")");
		}
		return text.toString();
	}
}
