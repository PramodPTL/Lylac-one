package com.salesmanager.core.model.customer;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Key of {@link CustomerStore}: one link per customer and store (ADR 0017). */
@Embeddable
public class CustomerStoreId implements Serializable {

	private static final long serialVersionUID = 1L;

	@Column(name = "CUSTOMER_ID", nullable = false)
	private Long customerId;

	@Column(name = "MERCHANT_ID", nullable = false)
	private Integer merchantId;

	public CustomerStoreId() {
	}

	public CustomerStoreId(Long customerId, Integer merchantId) {
		this.customerId = customerId;
		this.merchantId = merchantId;
	}

	public Long getCustomerId() {
		return customerId;
	}

	public Integer getMerchantId() {
		return merchantId;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof CustomerStoreId other)) {
			return false;
		}
		return Objects.equals(customerId, other.customerId) && Objects.equals(merchantId, other.merchantId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(customerId, merchantId);
	}
}
