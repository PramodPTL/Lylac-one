package com.salesmanager.test.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.services.order.CustomerCancelPolicy;
import com.salesmanager.core.business.services.order.CustomerCancelPolicy.Reason;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;

/** Customer frontend 4.3: a customer cancels only a placed order (D6), with an optional short reason (D8). */
class CustomerCancelPolicyTest {

	@Test
	void onlyAPlacedOrderCanBeCancelledByTheCustomer() {
		assertTrue(CustomerCancelPolicy.canCancel(OrderStatus.ORDERED));
		for (OrderStatus status : OrderStatus.values()) {
			if (status != OrderStatus.ORDERED) {
				assertFalse(CustomerCancelPolicy.canCancel(status), status.name());
			}
		}
		assertFalse(CustomerCancelPolicy.canCancel(null));
	}

	@Test
	void theReasonIsOptionalAndFromTheList() {
		assertEquals(Optional.empty(), CustomerCancelPolicy.reason(null));
		assertEquals(Optional.empty(), CustomerCancelPolicy.reason("  "));
		assertEquals(Optional.of(Reason.CHANGED_MIND), CustomerCancelPolicy.reason(" changed_mind "));
		assertThrows(IllegalArgumentException.class, () -> CustomerCancelPolicy.reason("PRICE"));
	}

	@Test
	void aNoteIsKeptOnlyWithAnotherReasonAndIsShort() {
		assertEquals("Bought it nearby", CustomerCancelPolicy.note(Optional.of(Reason.OTHER), "  Bought it nearby "));
		assertNull(CustomerCancelPolicy.note(Optional.of(Reason.CHANGED_MIND), "ignored"));
		assertNull(CustomerCancelPolicy.note(Optional.empty(), "ignored"));
		assertThrows(IllegalArgumentException.class,
				() -> CustomerCancelPolicy.note(Optional.of(Reason.OTHER), "x".repeat(201)));
	}

	@Test
	void theStepSaysTheCustomerCancelled() {
		assertEquals("CUSTOMER_OTHER", CustomerCancelPolicy.reasonCode(Optional.of(Reason.OTHER)));
		assertEquals("CUSTOMER_NONE", CustomerCancelPolicy.reasonCode(Optional.empty()));
		assertTrue(CustomerCancelPolicy.byCustomer("CUSTOMER_NONE"));
		assertFalse(CustomerCancelPolicy.byCustomer(null));
		assertFalse(CustomerCancelPolicy.byCustomer("STAFF"));
		assertEquals("Cancelled by the customer: Another reason (late)",
				CustomerCancelPolicy.comment(Optional.of(Reason.OTHER), "late"));
		assertEquals("Cancelled by the customer", CustomerCancelPolicy.comment(Optional.empty(), null));
	}
}
