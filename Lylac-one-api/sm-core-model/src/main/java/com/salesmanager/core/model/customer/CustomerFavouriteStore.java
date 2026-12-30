package com.salesmanager.core.model.customer;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * A pharmacy a customer marked as a favourite (brand site plan, module 6.6). Private to the
 * customer. Schema in Flyway V43__customer_favourite_store.sql.
 */
@Entity
@Table(name = "CUSTOMER_FAVOURITE_STORE", schema = "lylac_storefront",
		uniqueConstraints = @UniqueConstraint(name = "UQ_FAVOURITE_STORE", columnNames = { "CUSTOMER_ID", "MERCHANT_ID" }))
public class CustomerFavouriteStore {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "CUSTOMER_FAVOURITE_STORE_ID")
	private Long id;

	@Column(name = "CUSTOMER_ID", nullable = false)
	private Long customerId;

	@Column(name = "MERCHANT_ID", nullable = false)
	private Integer merchantId;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	protected CustomerFavouriteStore() {
	}

	public CustomerFavouriteStore(Long customerId, Integer merchantId, Instant createdAt) {
		this.customerId = customerId;
		this.merchantId = merchantId;
		this.createdAt = createdAt;
	}

	public Long getId() { return id; }
	public Long getCustomerId() { return customerId; }
	public Integer getMerchantId() { return merchantId; }
	public Instant getCreatedAt() { return createdAt; }
}
