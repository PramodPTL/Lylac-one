package com.lylac.erp.inventory.application;

import java.math.BigDecimal;
import java.util.List;

/**
 * Told synchronously, inside the order's transaction, when an online order's stock leaves the shelf
 * (dispatch or pickup) and when a dispatched order is cancelled. The sales module raises the order's
 * GST invoice (D23: online order invoice at fulfilment) and its credit note from it.
 */
public interface OrderFulfilmentListener {

	/** One consumed reservation: the batch the units came from and the price the customer paid per unit. */
	record Line(Long productId, Long batchId, int quantity, BigDecimal unitPrice) {
	}

	record Fulfilment(Integer businessId, Integer branchId, Long orderId, Long platformCustomerId, String customerName,
			String customerEmail, String customerPhone, List<Line> lines) {
	}

	void onFulfilled(Fulfilment fulfilment);

	void onCancelledAfterFulfilment(Integer businessId, Integer branchId, Long orderId);
}
