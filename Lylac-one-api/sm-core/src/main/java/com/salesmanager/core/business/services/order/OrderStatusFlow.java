package com.salesmanager.core.business.services.order;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import com.salesmanager.core.model.order.orderstatus.OrderStatus;

/**
 * The steps an order may move through (ADR 0020): placed, accepted and being prepared, then
 * out for delivery or ready for pickup, then delivered. An order can be cancelled until it is
 * delivered, and refunded after it is delivered. A delivery that did not reach the customer
 * goes back to being prepared.
 */
public final class OrderStatusFlow {

	private static final Map<OrderStatus, Set<OrderStatus>> NEXT = new EnumMap<>(OrderStatus.class);

	static {
		NEXT.put(OrderStatus.ORDERED, EnumSet.of(OrderStatus.PROCESSED, OrderStatus.CANCELED));
		NEXT.put(OrderStatus.PROCESSED,
				EnumSet.of(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.READY_FOR_PICKUP, OrderStatus.CANCELED));
		NEXT.put(OrderStatus.OUT_FOR_DELIVERY,
				EnumSet.of(OrderStatus.DELIVERED, OrderStatus.PROCESSED, OrderStatus.CANCELED));
		NEXT.put(OrderStatus.READY_FOR_PICKUP, EnumSet.of(OrderStatus.DELIVERED, OrderStatus.CANCELED));
		NEXT.put(OrderStatus.DELIVERED, EnumSet.of(OrderStatus.REFUNDED));
		NEXT.put(OrderStatus.REFUNDED, EnumSet.noneOf(OrderStatus.class));
		NEXT.put(OrderStatus.CANCELED, EnumSet.noneOf(OrderStatus.class));
	}

	private OrderStatusFlow() {
	}

	/** The steps an order at {@code from} may move to; none for a finished order. */
	public static Set<OrderStatus> next(OrderStatus from) {
		if (from == null) {
			return Collections.unmodifiableSet(EnumSet.of(OrderStatus.ORDERED));
		}
		return Collections.unmodifiableSet(NEXT.getOrDefault(from, EnumSet.noneOf(OrderStatus.class)));
	}

	/** True when an order at {@code from} may move to {@code to}. */
	public static boolean allowed(OrderStatus from, OrderStatus to) {
		return to != null && next(from).contains(to);
	}

	/**
	 * True when the move gives the ordered quantities back to the store's stock: an order
	 * cancelled before it was delivered took stock at checkout that the pharmacy still has.
	 */
	public static boolean returnsStock(OrderStatus from, OrderStatus to) {
		return to == OrderStatus.CANCELED && from != null && from != OrderStatus.DELIVERED
				&& from != OrderStatus.REFUNDED && from != OrderStatus.CANCELED;
	}
}
