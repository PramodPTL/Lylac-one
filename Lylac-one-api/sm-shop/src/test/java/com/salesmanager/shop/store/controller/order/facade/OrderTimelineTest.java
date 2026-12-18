package com.salesmanager.shop.store.controller.order.facade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.order.orderstatus.OrderStatusHistory;
import com.salesmanager.shop.model.order.history.ReadableOrderStep;

/** The customer's order timeline (ADR 0020). */
class OrderTimelineTest {

	private static final Date PLACED = new Date(1_766_000_000_000L);

	@Test
	void stepsFollowTheHistoryAndSkipNotes() {
		Order order = order(OrderStatus.OUT_FOR_DELIVERY,
				entry(1L, OrderStatus.ORDERED, PLACED, "Please ring the bell"),
				entry(2L, OrderStatus.PROCESSED, new Date(PLACED.getTime() + 60_000), null),
				// a note dated midnight, written after the PROCESSED step
				entry(3L, OrderStatus.PROCESSED, new Date(0), "Packed in the blue bag"),
				entry(4L, OrderStatus.OUT_FOR_DELIVERY, new Date(PLACED.getTime() + 120_000), "Driver is Ravi"));

		List<ReadableOrderStep> steps = OrderTimeline.steps(order);

		assertEquals(List.of("ORDERED", "PROCESSED", "OUT_FOR_DELIVERY"), steps.stream().map(ReadableOrderStep::getStatus).toList());
		assertEquals("2025-12-17T19:33:20Z", steps.get(0).getDate());
		assertEquals("2025-12-17T19:34:20Z", steps.get(1).getDate());
		assertEquals(List.of("PROCESSED", "DELIVERED", "CANCELED"), OrderTimeline.nextStatuses(order));
	}

	@Test
	void anOrderWithoutAnOrderedEntryStartsAtItsPurchaseTime() {
		Order order = order(OrderStatus.PROCESSED, entry(5L, OrderStatus.PROCESSED, PLACED, null));

		List<ReadableOrderStep> steps = OrderTimeline.steps(order);

		assertEquals(2, steps.size());
		assertEquals("ORDERED", steps.get(0).getStatus());
		assertEquals("2025-12-17T19:33:20Z", steps.get(0).getDate());
		assertEquals("PROCESSED", steps.get(1).getStatus());
	}

	@Test
	void aStatusSetWithoutHistoryIsShownLastWithoutATime() {
		Order order = order(OrderStatus.CANCELED, entry(1L, OrderStatus.ORDERED, PLACED, null));

		List<ReadableOrderStep> steps = OrderTimeline.steps(order);

		assertEquals(List.of("ORDERED", "CANCELED"), steps.stream().map(ReadableOrderStep::getStatus).toList());
		assertNull(steps.get(1).getDate());
		assertEquals(List.of(), OrderTimeline.nextStatuses(order));
	}

	private static Order order(OrderStatus status, OrderStatusHistory... history) {
		Order order = new Order();
		order.setStatus(status);
		order.setDatePurchased(PLACED);
		LinkedHashSet<OrderStatusHistory> set = new LinkedHashSet<>();
		// added newest first, so the test also checks the sort
		for (int i = history.length - 1; i >= 0; i--) {
			set.add(history[i]);
		}
		order.setOrderHistory(set);
		return order;
	}

	private static OrderStatusHistory entry(Long id, OrderStatus status, Date date, String comments) {
		OrderStatusHistory h = new OrderStatusHistory();
		h.setId(id);
		h.setStatus(status);
		h.setDateAdded(date);
		h.setComments(comments);
		return h;
	}
}
