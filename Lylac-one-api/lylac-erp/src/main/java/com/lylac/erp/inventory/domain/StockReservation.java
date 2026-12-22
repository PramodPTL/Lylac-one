package com.lylac.erp.inventory.domain;

import java.time.Instant;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Stock held for an online order, per FEFO batch (plan V2.8, D7). */
@Entity
@Table(name = "erp_stock_reservation", schema = "lylac_erp")
public class StockReservation extends BranchScopedEntity {

	@Column(name = "order_id", nullable = false, updatable = false)
	private Long orderId;

	@Column(name = "product_id", nullable = false, updatable = false)
	private Long productId;

	@Column(name = "batch_id", nullable = false)
	private Long batchId;

	@Column(name = "quantity", nullable = false)
	private int quantity;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private ReservationStatus status = ReservationStatus.ACTIVE;

	/** When an unconfirmed reservation is released; null once the pharmacy confirmed the order. */
	@Column(name = "expires_at")
	private Instant expiresAt;

	@Column(name = "closed_at")
	private Instant closedAt;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public Long getOrderId() { return orderId; }
	public void setOrderId(Long orderId) { this.orderId = orderId; }
	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public Long getBatchId() { return batchId; }
	public void setBatchId(Long batchId) { this.batchId = batchId; }
	public int getQuantity() { return quantity; }
	public void setQuantity(int quantity) { this.quantity = quantity; }
	public ReservationStatus getStatus() { return status; }
	public Instant getExpiresAt() { return expiresAt; }
	public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
	public Instant getClosedAt() { return closedAt; }

	public void close(ReservationStatus to) {
		status = to;
		closedAt = Instant.now();
	}
}
