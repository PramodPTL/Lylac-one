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
 * A customer's review of a pharmacy, written for one delivered order (storefront plan §9.3). One per
 * order. The pharmacy may reply once and edit the reply; it can never delete the review.
 */
@Entity
@Table(name = "STORE_REVIEW", schema = "lylac_storefront")
public class StoreReview {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	@Column(name = "MERCHANT_ID", nullable = false)
	private Integer merchantId;

	/** The author; the review goes with the account (decision S6). */
	@Column(name = "CUSTOMER_ID")
	private Long customerId;

	@Column(name = "ORDER_ID", nullable = false, unique = true)
	private Long orderId;

	@Column(name = "RATING", nullable = false)
	private Integer rating;

	@Column(name = "BODY", length = 1000)
	private String body;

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

	public Long getId() { return id; }
	public Integer getMerchantId() { return merchantId; }
	public void setMerchantId(Integer merchantId) { this.merchantId = merchantId; }
	public Long getCustomerId() { return customerId; }
	public void setCustomerId(Long customerId) { this.customerId = customerId; }
	public Long getOrderId() { return orderId; }
	public void setOrderId(Long orderId) { this.orderId = orderId; }
	public Integer getRating() { return rating; }
	public void setRating(Integer rating) { this.rating = rating; }
	public String getBody() { return body; }
	public void setBody(String body) { this.body = body; }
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
