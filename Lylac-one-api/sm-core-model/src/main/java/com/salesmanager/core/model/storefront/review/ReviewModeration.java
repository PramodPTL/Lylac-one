package com.salesmanager.core.model.storefront.review;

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
 * The log of Lylac-One's moderation decisions (storefront plan §9.3): which review, the new status,
 * the reason and who decided. Rows are only added.
 */
@Entity
@Table(name = "REVIEW_MODERATION", schema = "lylac_storefront")
public class ReviewModeration {

	public enum Kind {
		STORE, PRODUCT
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "KIND", nullable = false, length = 10)
	private Kind kind;

	@Column(name = "REVIEW_ID", nullable = false)
	private Long reviewId;

	@Enumerated(EnumType.STRING)
	@Column(name = "STATUS", nullable = false, length = 10)
	private ReviewStatus status;

	@Column(name = "REASON", nullable = false, length = 300)
	private String reason;

	@Column(name = "DECIDED_BY", nullable = false, length = 100)
	private String decidedBy;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	public Long getId() { return id; }
	public Kind getKind() { return kind; }
	public void setKind(Kind kind) { this.kind = kind; }
	public Long getReviewId() { return reviewId; }
	public void setReviewId(Long reviewId) { this.reviewId = reviewId; }
	public ReviewStatus getStatus() { return status; }
	public void setStatus(ReviewStatus status) { this.status = status; }
	public String getReason() { return reason; }
	public void setReason(String reason) { this.reason = reason; }
	public String getDecidedBy() { return decidedBy; }
	public void setDecidedBy(String decidedBy) { this.decidedBy = decidedBy; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
