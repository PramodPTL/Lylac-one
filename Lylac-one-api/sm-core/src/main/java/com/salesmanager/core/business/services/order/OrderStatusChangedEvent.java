package com.salesmanager.core.business.services.order;

import java.util.Date;

import com.salesmanager.core.model.order.orderstatus.OrderStatus;

/**
 * Published by {@link OrderService#changeStatus} once an order has moved to a new status, by an
 * admin or by the ERP (audit GAP-03). Listeners in the shop send the customer an e-mail. Staff
 * notes stay private, so the event does not carry them.
 *
 * @param orderId the order
 * @param storeId the order's store
 * @param from the status before, may be null
 * @param to the new status
 * @param changedAt when the change was made
 */
public record OrderStatusChangedEvent(Long orderId, Integer storeId, OrderStatus from, OrderStatus to,
		Date changedAt) {
}
