package com.salesmanager.core.model.storefront.review;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * What release R4 adds to Shopizer's PRODUCT_REVIEW, kept beside it so that table stays as it is
 * (storefront plan §10): the delivered order the review comes from, its status and the pharmacy's
 * reply. A product review with no detail row has no verified order and is not shown while reviews
 * are on.
 */
@Entity
@Table(name = "PRODUCT_REVIEW_DETAIL", schema = "lylac_storefront")
public class ProductReviewDetail {

	@Id
	@Column(name = "REVIEW_ID")
	private Long reviewId;

	@Column(name = "ORDER_ID", nullable = false)
	private Long orderId;

	@Column(name = "MERCHANT_ID", nullable = false)
	private Integer merchantId;

	@Enumerated(EnumType.STRING)
	@Column(name = "STATUS", nullable = false, length = 10)
	private ReviewStatus status = ReviewStatus.PUBLISHED;

	@Column(name = "REPLY", length = 1000)
	private String reply;

	@Column(name = "REPLIED_AT")
	private Instant repliedAt;

	@Column(name = "EDITED_AT")
	private Instant editedAt;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	public Long getReviewId() { return reviewId; }
	public void setReviewId(Long reviewId) { this.reviewId = reviewId; }
	public Long getOrderId() { return orderId; }
	public void setOrderId(Long orderId) { this.orderId = orderId; }
	public Integer getMerchantId() { return merchantId; }
	public void setMerchantId(Integer merchantId) { this.merchantId = merchantId; }
	public ReviewStatus getStatus() { return status; }
	public void setStatus(ReviewStatus status) { this.status = status; }
	public String getReply() { return reply; }
	public void setReply(String reply) { this.reply = reply; }
	public Instant getRepliedAt() { return repliedAt; }
	public void setRepliedAt(Instant repliedAt) { this.repliedAt = repliedAt; }
	public Instant getEditedAt() { return editedAt; }
	public void setEditedAt(Instant editedAt) { this.editedAt = editedAt; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
