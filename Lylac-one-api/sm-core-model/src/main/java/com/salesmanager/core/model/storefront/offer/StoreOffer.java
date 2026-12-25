package com.salesmanager.core.model.storefront.offer;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

/**
 * A pharmacy's offer code (storefront plan §9.2, ADR 0045): a percent or flat discount on the
 * lines the promotion guard allows, inside its categories when it has any. The pharmacy pays for
 * it (decision S4). Schema in Flyway V30__store_offers.sql. Money fields are locked once it has
 * been used; it is ended by status, never deleted.
 */
@Entity
@Table(name = "STORE_OFFER", schema = "lylac_storefront")
public class StoreOffer {

	public enum Kind {
		PERCENT, FLAT
	}

	public enum Status {
		ACTIVE, ENDED
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	@Column(name = "MERCHANT_ID", nullable = false)
	private Integer merchantId;

	/** Stored as the pharmacy typed it, in capitals; looked up without regard to case. */
	@Column(name = "CODE", nullable = false, length = 20)
	private String code;

	@Column(name = "TITLE", nullable = false, length = 80)
	private String title;

	@Column(name = "TERMS", length = 500)
	private String terms;

	@Enumerated(EnumType.STRING)
	@Column(name = "KIND", nullable = false, length = 10)
	private Kind kind;

	/** A percent (above 0, at most 90) or rupees. */
	@Column(name = "OFFER_VALUE", nullable = false, precision = 12, scale = 2)
	private BigDecimal value;

	@Column(name = "MIN_ORDER", precision = 12, scale = 2)
	private BigDecimal minOrder;

	@Column(name = "MAX_DISCOUNT", precision = 12, scale = 2)
	private BigDecimal maxDiscount;

	@Column(name = "STARTS_AT", nullable = false)
	private Instant startsAt;

	/** The last minute the offer can be used (India time, end minute included). */
	@Column(name = "ENDS_AT", nullable = false)
	private Instant endsAt;

	@Column(name = "TOTAL_LIMIT")
	private Integer totalLimit;

	@Column(name = "CUSTOMER_LIMIT")
	private Integer customerLimit;

	@Column(name = "USED_COUNT", nullable = false)
	private int usedCount;

	@Enumerated(EnumType.STRING)
	@Column(name = "STATUS", nullable = false, length = 10)
	private Status status = Status.ACTIVE;

	/** The store's categories the offer is limited to; none means every eligible line. */
	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "STORE_OFFER_CATEGORY", schema = "lylac_storefront",
			joinColumns = @JoinColumn(name = "OFFER_ID"))
	@Column(name = "CATEGORY_ID", nullable = false)
	private Set<Long> categoryIds = new LinkedHashSet<>();

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	@Column(name = "UPDATED_AT", nullable = false)
	private Instant updatedAt;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public Integer getMerchantId() { return merchantId; }
	public void setMerchantId(Integer merchantId) { this.merchantId = merchantId; }
	public String getCode() { return code; }
	public void setCode(String code) { this.code = code; }
	public String getTitle() { return title; }
	public void setTitle(String title) { this.title = title; }
	public String getTerms() { return terms; }
	public void setTerms(String terms) { this.terms = terms; }
	public Kind getKind() { return kind; }
	public void setKind(Kind kind) { this.kind = kind; }
	public BigDecimal getValue() { return value; }
	public void setValue(BigDecimal value) { this.value = value; }
	public BigDecimal getMinOrder() { return minOrder; }
	public void setMinOrder(BigDecimal minOrder) { this.minOrder = minOrder; }
	public BigDecimal getMaxDiscount() { return maxDiscount; }
	public void setMaxDiscount(BigDecimal maxDiscount) { this.maxDiscount = maxDiscount; }
	public Instant getStartsAt() { return startsAt; }
	public void setStartsAt(Instant startsAt) { this.startsAt = startsAt; }
	public Instant getEndsAt() { return endsAt; }
	public void setEndsAt(Instant endsAt) { this.endsAt = endsAt; }
	public Integer getTotalLimit() { return totalLimit; }
	public void setTotalLimit(Integer totalLimit) { this.totalLimit = totalLimit; }
	public Integer getCustomerLimit() { return customerLimit; }
	public void setCustomerLimit(Integer customerLimit) { this.customerLimit = customerLimit; }
	public int getUsedCount() { return usedCount; }
	public void setUsedCount(int usedCount) { this.usedCount = usedCount; }
	public Status getStatus() { return status; }
	public void setStatus(Status status) { this.status = status; }
	public Set<Long> getCategoryIds() { return categoryIds; }
	public void setCategoryIds(Set<Long> categoryIds) { this.categoryIds = categoryIds; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
	public Instant getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
