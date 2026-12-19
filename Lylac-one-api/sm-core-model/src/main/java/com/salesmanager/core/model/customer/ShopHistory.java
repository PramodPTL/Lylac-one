package com.salesmanager.core.model.customer;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * When a signed-in customer last did something at a store, for "recently visited shops"
 * (ADR 0025). Private to the customer: it is not a {@link CustomerStore} link and no store can
 * read it. The schema (with foreign keys that delete the row with its customer or store) is in
 * Flyway V9__shop_history.sql.
 */
@Entity
@Table(name = "CUSTOMER_SHOP_HISTORY",
		uniqueConstraints = @UniqueConstraint(name = "UK_SHOP_HISTORY_CUSTOMER_STORE",
				columnNames = { "CUSTOMER_ID", "MERCHANT_ID" }),
		indexes = {
				@Index(name = "IDX_SHOP_HISTORY_RECENT",
						columnList = "CUSTOMER_ID, LAST_INTERACTION_AT DESC, SHOP_HISTORY_ID DESC"),
				@Index(name = "IDX_SHOP_HISTORY_MERCHANT", columnList = "MERCHANT_ID") })
public class ShopHistory {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "SHOP_HISTORY_ID")
	private Long id;

	@Column(name = "CUSTOMER_ID", nullable = false)
	private Long customerId;

	@Column(name = "MERCHANT_ID", nullable = false)
	private Integer merchantId;

	@Column(name = "LAST_INTERACTION_AT", nullable = false)
	private Instant lastInteractionAt;

	public ShopHistory() {
	}

	public ShopHistory(Long customerId, Integer merchantId, Instant lastInteractionAt) {
		this.customerId = customerId;
		this.merchantId = merchantId;
		this.lastInteractionAt = lastInteractionAt;
	}

	public Long getId() {
		return id;
	}

	public Long getCustomerId() {
		return customerId;
	}

	public Integer getMerchantId() {
		return merchantId;
	}

	public Instant getLastInteractionAt() {
		return lastInteractionAt;
	}
}
