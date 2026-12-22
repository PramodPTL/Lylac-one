package com.lylac.erp.inventory.application;

import java.math.BigDecimal;

import com.lylac.erp.inventory.domain.MovementType;

/**
 * Published inside the inventory transaction whenever the units held in stock (on hand plus
 * quarantined) change, or a batch's cost is corrected. Accounting values stock from it (perpetual
 * inventory at batch cost, decision D25). {@code units} is the change in units held;
 * {@code unitCostChange} is set instead for a cost correction of {@code units} units.
 */
public record StockValueEvent(Integer businessId, Integer branchId, Long movementId, Long batchId, Long productId,
		MovementType type, int units, BigDecimal unitCost, BigDecimal unitCostChange, String referenceType,
		Long referenceId, BigDecimal amount) {

	/** The change in carried stock value; {@code amount} when given (always, since phase 12), else units times cost. */
	public BigDecimal value() {
		if (amount != null) {
			return amount;
		}
		BigDecimal per = unitCostChange != null ? unitCostChange : unitCost;
		return per == null ? BigDecimal.ZERO : per.multiply(BigDecimal.valueOf(units));
	}
}
