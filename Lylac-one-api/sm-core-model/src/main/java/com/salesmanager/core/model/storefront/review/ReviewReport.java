package com.salesmanager.core.model.storefront.review;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A report of one review by a signed-in customer or by the pharmacy's staff, with a reason
 * (storefront plan §9.3). One per person and review.
 */
@Entity
@Table(name = "REVIEW_REPORT", schema = "lylac_storefront")
public class ReviewReport {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	@Column(name = "STORE_REVIEW_ID")
	private Long storeReviewId;

	@Column(name = "PRODUCT_REVIEW_ID")
	private Long productReviewId;

	@Column(name = "REPORTER_CUSTOMER_ID")
	private Long reporterCustomerId;

	@Column(name = "REPORTER_USER_ID")
	private Long reporterUserId;

	@Column(name = "REASON", nullable = false, length = 300)
	private String reason;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	public Long getId() { return id; }
	public Long getStoreReviewId() { return storeReviewId; }
	public void setStoreReviewId(Long storeReviewId) { this.storeReviewId = storeReviewId; }
	public Long getProductReviewId() { return productReviewId; }
	public void setProductReviewId(Long productReviewId) { this.productReviewId = productReviewId; }
	public Long getReporterCustomerId() { return reporterCustomerId; }
	public void setReporterCustomerId(Long reporterCustomerId) { this.reporterCustomerId = reporterCustomerId; }
	public Long getReporterUserId() { return reporterUserId; }
	public void setReporterUserId(Long reporterUserId) { this.reporterUserId = reporterUserId; }
	public String getReason() { return reason; }
	public void setReason(String reason) { this.reason = reason; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
