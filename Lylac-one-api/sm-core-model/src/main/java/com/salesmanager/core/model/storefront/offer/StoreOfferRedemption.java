package com.salesmanager.core.model.storefront.offer;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One use of an offer by one order (storefront plan §9.2). USED when the order is placed; RELEASED,
 * with the use given back, when the order is cancelled before delivery. One per order.
 */
@Entity
@Table(name = "STORE_OFFER_REDEMPTION", schema = "lylac_storefront")
public class StoreOfferRedemption {

	public enum Status {
		USED, RELEASED
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	@Column(name = "OFFER_ID", nullable = false)
	private Long offerId;

	@Column(name = "MERCHANT_ID", nullable = false)
	private Integer merchantId;

	@Column(name = "ORDER_ID", nullable = false)
	private Long orderId;

	/** Null for a guest's order. */
	@Column(name = "CUSTOMER_ID")
	private Long customerId;

	@Column(name = "AMOUNT", nullable = false, precision = 12, scale = 2)
	private BigDecimal amount;

	@Enumerated(EnumType.STRING)
	@Column(name = "STATUS", nullable = false, length = 10)
	private Status status = Status.USED;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	@Column(name = "RELEASED_AT")
	private Instant releasedAt;

	public Long getId() { return id; }
	public Long getOfferId() { return offerId; }
	public void setOfferId(Long offerId) { this.offerId = offerId; }
	public Integer getMerchantId() { return merchantId; }
	public void setMerchantId(Integer merchantId) { this.merchantId = merchantId; }
	public Long getOrderId() { return orderId; }
	public void setOrderId(Long orderId) { this.orderId = orderId; }
	public Long getCustomerId() { return customerId; }
	public void setCustomerId(Long customerId) { this.customerId = customerId; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public Status getStatus() { return status; }
	public void setStatus(Status status) { this.status = status; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
	public Instant getReleasedAt() { return releasedAt; }
	public void setReleasedAt(Instant releasedAt) { this.releasedAt = releasedAt; }
}
