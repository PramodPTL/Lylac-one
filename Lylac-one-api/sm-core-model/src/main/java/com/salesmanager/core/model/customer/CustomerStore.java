package com.salesmanager.core.model.customer;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

/**
 * A store that a customer has used (ADR 0017). One customer account works at every store; this
 * row is what lets a store's admins see the customer. Created once, by registration, sign-in or
 * an order at the store. The schema (with foreign keys that delete the row with its customer or
 * store) is in Flyway V3__customer_accounts.sql.
 */
@Entity
@Table(name = "CUSTOMER_STORE")
public class CustomerStore {

	public enum LinkSource {
		REGISTERED, SIGN_IN, ORDER
	}

	@EmbeddedId
	private CustomerStoreId id;

	@Enumerated(EnumType.STRING)
	@Column(name = "LINK_SOURCE", length = 20, nullable = false)
	private LinkSource linkSource;

	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "DATE_CREATED", nullable = false)
	private Date dateCreated;

	public CustomerStore() {
	}

	public CustomerStore(Long customerId, Integer merchantId, LinkSource linkSource) {
		this.id = new CustomerStoreId(customerId, merchantId);
		this.linkSource = linkSource;
		this.dateCreated = new Date();
	}

	public CustomerStoreId getId() {
		return id;
	}

	public LinkSource getLinkSource() {
		return linkSource;
	}

	public Date getDateCreated() {
		return dateCreated;
	}
}
