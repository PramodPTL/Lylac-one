package com.lylac.erp.inventory.domain;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * One stock change (plan V2.4): the deltas it made and the balance after it. A batch's balance always
 * equals the sum of its movements. The idempotency key is unique per business, so a retried call
 * that changes stock changes it once (baseline 13.12).
 */
@Entity
@Table(name = "erp_inventory_movement", schema = "lylac_erp")
public class InventoryMovement extends BranchScopedEntity {

	@Column(name = "batch_id", nullable = false, updatable = false)
	private Long batchId;

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Enumerated(EnumType.STRING)
	@Column(name = "movement_type", nullable = false, length = 30, updatable = false)
	private MovementType type;

	@Column(name = "on_hand_change", nullable = false, updatable = false)
	private int onHandChange;

	@Column(name = "reserved_change", nullable = false, updatable = false)
	private int reservedChange;

	@Column(name = "quarantined_change", nullable = false, updatable = false)
	private int quarantinedChange;

	@Column(name = "on_hand_after", nullable = false, updatable = false)
	private int onHandAfter;

	@Column(name = "reserved_after", nullable = false, updatable = false)
	private int reservedAfter;

	@Column(name = "quarantined_after", nullable = false, updatable = false)
	private int quarantinedAfter;

	/** Source document type and id, for example SALES_INVOICE 42 or ORDER 1001. */
	@Column(name = "reference_type", length = 30, updatable = false)
	private String referenceType;

	@Column(name = "reference_id", updatable = false)
	private Long referenceId;

	@Column(name = "idempotency_key", length = 120, updatable = false)
	private String idempotencyKey;

	@Column(name = "reason", length = 300, updatable = false)
	private String reason;

	@Column(name = "actor_user_id", updatable = false)
	private Long actorUserId;

	/**
	 * Change in the batch's carried stock value (units held times unit cost, rounded to paise) caused
	 * by this movement; the stock account moves by exactly this, so it always equals the batches' value.
	 * Null on rows written before phase 12.
	 */
	@Column(name = "value_change", precision = 18, scale = 2, updatable = false)
	private java.math.BigDecimal valueChange;

	public Long getBatchId() { return batchId; }
	public void setBatchId(Long batchId) { this.batchId = batchId; }
	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public MovementType getType() { return type; }
	public void setType(MovementType type) { this.type = type; }
	public int getOnHandChange() { return onHandChange; }
	public int getReservedChange() { return reservedChange; }
	public int getQuarantinedChange() { return quarantinedChange; }
	public void setChanges(int onHand, int reserved, int quarantined) {
		this.onHandChange = onHand;
		this.reservedChange = reserved;
		this.quarantinedChange = quarantined;
	}
	public int getOnHandAfter() { return onHandAfter; }
	public int getReservedAfter() { return reservedAfter; }
	public int getQuarantinedAfter() { return quarantinedAfter; }
	public void setAfter(InventoryBalance b) {
		this.onHandAfter = b.getOnHand();
		this.reservedAfter = b.getReserved();
		this.quarantinedAfter = b.getQuarantined();
	}
	public String getReferenceType() { return referenceType; }
	public void setReferenceType(String referenceType) { this.referenceType = referenceType; }
	public Long getReferenceId() { return referenceId; }
	public void setReferenceId(Long referenceId) { this.referenceId = referenceId; }
	public String getIdempotencyKey() { return idempotencyKey; }
	public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
	public java.math.BigDecimal getValueChange() { return valueChange; }
	public void setValueChange(java.math.BigDecimal valueChange) { this.valueChange = valueChange; }
	public String getReason() { return reason; }
	public void setReason(String reason) { this.reason = reason; }
	public Long getActorUserId() { return actorUserId; }
	public void setActorUserId(Long actorUserId) { this.actorUserId = actorUserId; }
}
