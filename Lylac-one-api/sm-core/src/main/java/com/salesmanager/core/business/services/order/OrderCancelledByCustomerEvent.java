package com.salesmanager.core.business.services.order;

import java.util.Date;

/**
 * Published by {@link OrderService#cancelByCustomer} after a customer cancelled their own order
 * (customer frontend 4.3, decision D8). A listener in the shop e-mails the store. The customer's own
 * e-mail follows from {@link OrderStatusChangedEvent}, as for every status change.
 *
 * @param orderId the order
 * @param storeId the order's store
 * @param reasonLabel the reason in words, or null when none was given
 * @param note the customer's note, or null
 * @param cancelledAt when
 */
public record OrderCancelledByCustomerEvent(Long orderId, Integer storeId, String reasonLabel, String note,
		Date cancelledAt) {
}
