package com.lylac.erp.common.domain;

import java.time.Instant;

import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;

/**
 * Base of every ERP record owned by one pharmacy business (baseline 4.4, plan V1.4). The business
 * id is the id of the top-level MerchantStore (decision D2). It is set once and never updated.
 * Repositories always filter by it explicitly; the erpBusiness filter is a second line of defence
 * that ErpTenantFilterAspect switches on for every repository call made inside an ERP context.
 */
@MappedSuperclass
@FilterDef(name = BusinessScopedEntity.FILTER, parameters = @ParamDef(name = "businessId", type = Integer.class))
@Filter(name = BusinessScopedEntity.FILTER, condition = "business_id = :businessId")
public abstract class BusinessScopedEntity {

	public static final String FILTER = "erpBusiness";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "business_id", nullable = false, updatable = false)
	private Integer businessId;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@PrePersist
	protected void onCreate() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	public Long getId() {
		return id;
	}

	public Integer getBusinessId() {
		return businessId;
	}

	public void setBusinessId(Integer businessId) {
		if (this.businessId != null && !this.businessId.equals(businessId)) {
			throw new IllegalStateException("The business of an ERP record never changes");
		}
		this.businessId = businessId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
