package com.salesmanager.core.model.customer;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * A product on one of a customer's saved lists (ADR 0042, customer frontend Phase 2a). Private to
 * the customer. Schema in Flyway V27__customer_saved_product.sql.
 */
@Entity
@Table(name = "CUSTOMER_SAVED_PRODUCT", schema = "lylac_storefront",
		uniqueConstraints = @UniqueConstraint(name = "UQ_SAVED_PRODUCT", columnNames = { "CUSTOMER_ID", "PRODUCT_ID", "LIST_TYPE" }))
public class CustomerSavedProduct {

	public enum ListType {
		WISHLIST, SAVED_FOR_LATER
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "CUSTOMER_SAVED_PRODUCT_ID")
	private Long id;

	@Column(name = "CUSTOMER_ID", nullable = false)
	private Long customerId;

	@Column(name = "PRODUCT_ID", nullable = false)
	private Long productId;

	/** The product's store, copied at save time. */
	@Column(name = "MERCHANT_ID", nullable = false)
	private Integer merchantId;

	@Enumerated(EnumType.STRING)
	@Column(name = "LIST_TYPE", nullable = false, length = 20)
	private ListType listType;

	@Column(name = "SKU", length = 100)
	private String sku;

	@Column(name = "QUANTITY", nullable = false)
	private int quantity = 1;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	public Long getId() { return id; }
	public Long getCustomerId() { return customerId; }
	public void setCustomerId(Long customerId) { this.customerId = customerId; }
	public Long getProductId() { return productId; }
	public void setProductId(Long productId) { this.productId = productId; }
	public Integer getMerchantId() { return merchantId; }
	public void setMerchantId(Integer merchantId) { this.merchantId = merchantId; }
	public ListType getListType() { return listType; }
	public void setListType(ListType listType) { this.listType = listType; }
	public String getSku() { return sku; }
	public void setSku(String sku) { this.sku = sku; }
	public int getQuantity() { return quantity; }
	public void setQuantity(int quantity) { this.quantity = quantity; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
