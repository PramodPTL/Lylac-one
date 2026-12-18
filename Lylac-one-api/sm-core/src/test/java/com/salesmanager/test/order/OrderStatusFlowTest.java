package com.salesmanager.test.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.services.order.OrderStatusFlow;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;

/** The steps a pharmacy may move an order through (ADR 0020). */
class OrderStatusFlowTest {

	@Test
	void aDeliveredOrderGoesThroughPreparedAndOutForDelivery() {
		assertTrue(OrderStatusFlow.allowed(null, OrderStatus.ORDERED));
		assertTrue(OrderStatusFlow.allowed(OrderStatus.ORDERED, OrderStatus.PROCESSED));
		assertTrue(OrderStatusFlow.allowed(OrderStatus.PROCESSED, OrderStatus.OUT_FOR_DELIVERY));
		assertTrue(OrderStatusFlow.allowed(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DELIVERED));
		assertTrue(OrderStatusFlow.allowed(OrderStatus.DELIVERED, OrderStatus.REFUNDED));
	}

	@Test
	void aPickupOrderGoesThroughReadyForPickup() {
		assertTrue(OrderStatusFlow.allowed(OrderStatus.PROCESSED, OrderStatus.READY_FOR_PICKUP));
		assertTrue(OrderStatusFlow.allowed(OrderStatus.READY_FOR_PICKUP, OrderStatus.DELIVERED));
		assertFalse(OrderStatusFlow.allowed(OrderStatus.READY_FOR_PICKUP, OrderStatus.OUT_FOR_DELIVERY));
	}

	@Test
	void aDeliveryThatFailsGoesBackToPrepared() {
		assertTrue(OrderStatusFlow.allowed(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.PROCESSED));
	}

	@Test
	void stepsCannotBeSkippedOrUndone() {
		assertFalse(OrderStatusFlow.allowed(OrderStatus.ORDERED, OrderStatus.DELIVERED));
		assertFalse(OrderStatusFlow.allowed(OrderStatus.ORDERED, OrderStatus.OUT_FOR_DELIVERY));
		assertFalse(OrderStatusFlow.allowed(OrderStatus.DELIVERED, OrderStatus.CANCELED));
		assertFalse(OrderStatusFlow.allowed(OrderStatus.PROCESSED, OrderStatus.ORDERED));
		assertFalse(OrderStatusFlow.allowed(OrderStatus.PROCESSED, null));
	}

	@Test
	void finishedOrdersHaveNoNextStep() {
		assertTrue(OrderStatusFlow.next(OrderStatus.CANCELED).isEmpty());
		assertTrue(OrderStatusFlow.next(OrderStatus.REFUNDED).isEmpty());
		assertEquals(Set.of(OrderStatus.DELIVERED, OrderStatus.CANCELED),
				OrderStatusFlow.next(OrderStatus.READY_FOR_PICKUP));
	}

	@Test
	void onlyACancelBeforeDeliveryReturnsStock() {
		assertTrue(OrderStatusFlow.returnsStock(OrderStatus.ORDERED, OrderStatus.CANCELED));
		assertTrue(OrderStatusFlow.returnsStock(OrderStatus.PROCESSED, OrderStatus.CANCELED));
		assertTrue(OrderStatusFlow.returnsStock(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.CANCELED));
		assertTrue(OrderStatusFlow.returnsStock(OrderStatus.READY_FOR_PICKUP, OrderStatus.CANCELED));
		assertFalse(OrderStatusFlow.returnsStock(OrderStatus.DELIVERED, OrderStatus.CANCELED));
		assertFalse(OrderStatusFlow.returnsStock(OrderStatus.CANCELED, OrderStatus.CANCELED));
		assertFalse(OrderStatusFlow.returnsStock(OrderStatus.DELIVERED, OrderStatus.REFUNDED));
	}
}
