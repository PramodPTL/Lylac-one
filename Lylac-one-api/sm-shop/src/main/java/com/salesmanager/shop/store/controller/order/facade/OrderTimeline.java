package com.salesmanager.shop.store.controller.order.facade;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

import com.salesmanager.core.business.services.order.OrderStatusFlow;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.order.orderstatus.OrderStatusHistory;
import com.salesmanager.shop.model.order.history.ReadableOrderStep;

/**
 * Turns an order's status history into the steps a customer sees on the order page (ADR 0020).
 * Only the status and its time are given out. Staff notes (the history comments) never are.
 */
public final class OrderTimeline {

	private OrderTimeline() {
	}

	/**
	 * The steps the order reached, oldest first. A note the staff added without changing the
	 * status does not repeat the step. An order whose history has no ORDERED entry starts with
	 * ORDERED at its purchase time. When the order's status is not the last step, it is added
	 * last with no time.
	 */
	public static List<ReadableOrderStep> steps(Order order) {
		List<OrderStatusHistory> history = new ArrayList<>();
		if (order.getOrderHistory() != null) {
			for (OrderStatusHistory h : order.getOrderHistory()) {
				if (h != null && h.getStatus() != null) {
					history.add(h);
				}
			}
		}
		// The order the entries were written in. Dates are not used to sort: a note the admin adds
		// carries the day only (midnight), which would put it before the same day's real steps.
		history.sort(Comparator.comparing(OrderStatusHistory::getId, Comparator.nullsLast(Comparator.naturalOrder())));

		List<ReadableOrderStep> steps = new ArrayList<>();
		OrderStatus last = null;
		if (history.isEmpty() || history.get(0).getStatus() != OrderStatus.ORDERED) {
			steps.add(new ReadableOrderStep(OrderStatus.ORDERED.name(), iso(order.getDatePurchased())));
			last = OrderStatus.ORDERED;
		}
		for (OrderStatusHistory h : history) {
			if (h.getStatus() == last) {
				continue;
			}
			ReadableOrderStep step = new ReadableOrderStep(h.getStatus().name(), iso(h.getDateAdded()));
			// a cancel the customer made themselves (customer frontend 4.3); staff notes stay out
			if (h.getStatus() == OrderStatus.CANCELED
					&& com.salesmanager.core.business.services.order.CustomerCancelPolicy.byCustomer(h.getReasonCode())) {
				step.setByCustomer(Boolean.TRUE);
			}
			steps.add(step);
			last = h.getStatus();
		}
		if (order.getStatus() != null && order.getStatus() != last) {
			steps.add(new ReadableOrderStep(order.getStatus().name(), null));
		}
		return steps;
	}

	/** The statuses the order may move to next, in the order the OrderStatus enum declares them. */
	public static List<String> nextStatuses(Order order) {
		List<String> next = new ArrayList<>();
		for (OrderStatus s : OrderStatusFlow.next(order.getStatus())) {
			next.add(s.name());
		}
		return next;
	}

	private static String iso(Date date) {
		// from the milliseconds: a date column read back is a java.sql.Date, whose toInstant() throws
		return date == null ? null : DateTimeFormatter.ISO_INSTANT.format(java.time.Instant.ofEpochMilli(date.getTime()));
	}
}
