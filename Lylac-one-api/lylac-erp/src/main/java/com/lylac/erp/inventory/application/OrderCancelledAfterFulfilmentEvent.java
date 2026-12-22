package com.lylac.erp.inventory.application;

/**
 * An order cancelled after its stock left the shelf: the goods come back into quarantine, never
 * straight onto the shelf (baseline 13.5). The sales module records the return against the invoice.
 */
public record OrderCancelledAfterFulfilmentEvent(Integer businessId, Integer branchId, Long orderId) {
}
