package com.lylac.erp.inventory.application;

import java.util.List;

import com.lylac.erp.inventory.domain.StockReservation;

/**
 * Published inside the order's transaction when an online order's reservations are consumed (it is
 * dispatched or ready for pickup). The sales module creates the order's GST invoice from it (D23).
 */
public record OrderFulfilledEvent(Integer businessId, Integer branchId, Long orderId,
		List<StockReservation> consumed) {
}
