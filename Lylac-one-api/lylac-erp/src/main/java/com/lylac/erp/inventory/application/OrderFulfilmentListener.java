package com.lylac.erp.inventory.application;

import java.math.BigDecimal;
import java.util.List;

/**
 * Told synchronously, inside the order's transaction, when an online order's stock leaves the shelf
 * (dispatch or pickup) and when a dispatched order is cancelled. The sales module raises the order's
 * GST invoice (D23: online order invoice at fulfilment) and its credit note from it.
 */
public interface OrderFulfilmentListener {

	/**
	 * One consumed reservation: the batch the units came from, the price per unit before discount,
	 * the offer discount on these units in rupees (storefront plan R3; zero without an offer), and the base units
	 * reserved for one unit ordered, 12 for a strip of 12, which names the unit on the invoice (units plan, phase 4).
	 */
	record Line(Long productId, Long batchId, int quantity, BigDecimal unitPrice, BigDecimal discount, int unitsPerItem) {

		public Line(Long productId, Long batchId, int quantity, BigDecimal unitPrice, BigDecimal discount) {
			this(productId, batchId, quantity, unitPrice, discount, 1);
		}

		public Line(Long productId, Long batchId, int quantity, BigDecimal unitPrice) {
			this(productId, batchId, quantity, unitPrice, BigDecimal.ZERO, 1);
		}
	}

	/**
	 * {@code deliveryMethod} is DELIVERY or PICKUP and {@code deliveryState} the GST state code of the delivery
	 * address (null for a pickup or when unknown): the invoice's place of supply comes from them (GST fix plan S1).
	 */
	/**
	 * A fulfilled order. {@code deliveryCharge} is what the order charged for delivery (its shipping and handling
	 * totals, GST included) and {@code orderTotal} what the customer was asked to pay (GST fix plan S4).
	 */
	record Fulfilment(Integer businessId, Integer branchId, Long orderId, Long platformCustomerId, String customerName,
			String customerEmail, String customerPhone, List<Line> lines, String deliveryMethod, String deliveryState,
			BigDecimal deliveryCharge, BigDecimal orderTotal) {

		public Fulfilment(Integer businessId, Integer branchId, Long orderId, Long platformCustomerId, String customerName,
				String customerEmail, String customerPhone, List<Line> lines, String deliveryMethod, String deliveryState) {
			this(businessId, branchId, orderId, platformCustomerId, customerName, customerEmail, customerPhone, lines,
					deliveryMethod, deliveryState, null, null);
		}

		/** A fulfilment with no delivery details: the invoice falls back to the branch's state. */
		public Fulfilment(Integer businessId, Integer branchId, Long orderId, Long platformCustomerId, String customerName,
				String customerEmail, String customerPhone, List<Line> lines) {
			this(businessId, branchId, orderId, platformCustomerId, customerName, customerEmail, customerPhone, lines, null,
					null);
		}
	}

	void onFulfilled(Fulfilment fulfilment);

	void onCancelledAfterFulfilment(Integer businessId, Integer branchId, Long orderId);
}
