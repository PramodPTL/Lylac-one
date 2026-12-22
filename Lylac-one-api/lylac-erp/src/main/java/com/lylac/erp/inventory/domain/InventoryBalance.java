package com.lylac.erp.inventory.domain;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Stock of one batch (plan V2.4): on hand (sellable physical stock), reserved (part of on hand held
 * for online orders) and quarantined (physical stock that cannot be sold, such as returns awaiting
 * inspection). Only InventoryService writes it, always with a movement. Database checks: all three
 * zero or more and reserved never above on hand.
 */
@Entity
@Table(name = "erp_inventory_balance", schema = "lylac_erp")
public class InventoryBalance extends BranchScopedEntity {

	@Column(name = "batch_id", nullable = false, unique = true, updatable = false)
	private Long batchId;

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Column(name = "on_hand", nullable = false)
	private int onHand;

	@Column(name = "reserved", nullable = false)
	private int reserved;

	@Column(name = "quarantined", nullable = false)
	private int quarantined;

	public Long getBatchId() { return batchId; }
	public void setBatchId(Long batchId) { this.batchId = batchId; }
	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public int getOnHand() { return onHand; }
	public int getReserved() { return reserved; }
	public int getQuarantined() { return quarantined; }

	public int available() {
		return onHand - reserved;
	}

	/** Applies a change; refuses one that would break the balance rules. Package-level use: InventoryService. */
	public void apply(int onHandDelta, int reservedDelta, int quarantinedDelta) {
		int newOnHand = onHand + onHandDelta;
		int newReserved = reserved + reservedDelta;
		int newQuarantined = quarantined + quarantinedDelta;
		if (newOnHand < 0 || newReserved < 0 || newQuarantined < 0 || newReserved > newOnHand) {
			throw new IllegalStateException("Stock change would make the balance negative or over-reserved");
		}
		onHand = newOnHand;
		reserved = newReserved;
		quarantined = newQuarantined;
	}
}
