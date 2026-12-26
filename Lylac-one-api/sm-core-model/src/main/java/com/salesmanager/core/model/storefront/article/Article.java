package com.salesmanager.core.model.storefront.article;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A health article (storefront plan §9.4). DRAFT, IN_REVIEW, PUBLISHED, ARCHIVED. The body is a list
 * of blocks in JSON, never HTML. A published article being changed keeps its public text, title and
 * summary; the change waits in the working copy (draft fields) until a reviewer approves it.
 */
@Entity
@Table(name = "ARTICLE", schema = "lylac_storefront")
public class Article {

	public enum Status {
		DRAFT, IN_REVIEW, PUBLISHED, ARCHIVED
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	/** Null for Lylac-One's library. */
	@Column(name = "MERCHANT_ID")
	private Integer merchantId;

	@Column(name = "SLUG", nullable = false, length = 120)
	private String slug;

	@Column(name = "TITLE", nullable = false, length = 160)
	private String title;

	@Column(name = "SUMMARY", nullable = false, length = 300)
	private String summary;

	@Column(name = "CATEGORY", nullable = false, length = 60)
	private String category;

	@Column(name = "COVER_IMAGE", length = 500)
	private String coverImage;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "BLOCKS", nullable = false, columnDefinition = "jsonb")
	private String blocks;

	@Column(name = "DRAFT_TITLE", length = 160)
	private String draftTitle;

	@Column(name = "DRAFT_SUMMARY", length = 300)
	private String draftSummary;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "DRAFT_BLOCKS", columnDefinition = "jsonb")
	private String draftBlocks;

	/** The working copy of a published article: DRAFT or IN_REVIEW; null when there is none. */
	@Enumerated(EnumType.STRING)
	@Column(name = "DRAFT_STATUS", length = 12)
	private Status draftStatus;

	@Column(name = "AUTHOR_NAME", nullable = false, length = 120)
	private String authorName;

	/** The admin user who wrote it; that user cannot approve it. */
	@Column(name = "CREATED_BY")
	private Long createdBy;

	@Column(name = "REVIEWER_ID")
	private Long reviewerId;

	@Column(name = "REVIEWED_AT")
	private Instant reviewedAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "STATUS", nullable = false, length = 12)
	private Status status = Status.DRAFT;

	@Column(name = "PUBLISHED_AT")
	private Instant publishedAt;

	@Column(name = "REVIEW_NOTE", length = 500)
	private String reviewNote;

	@Column(name = "META_TITLE", length = 70)
	private String metaTitle;

	@Column(name = "META_DESCRIPTION", length = 160)
	private String metaDescription;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	@Column(name = "UPDATED_AT", nullable = false)
	private Instant updatedAt;

	public Long getId() { return id; }
	public Integer getMerchantId() { return merchantId; }
	public void setMerchantId(Integer merchantId) { this.merchantId = merchantId; }
	public String getSlug() { return slug; }
	public void setSlug(String slug) { this.slug = slug; }
	public String getTitle() { return title; }
	public void setTitle(String title) { this.title = title; }
	public String getSummary() { return summary; }
	public void setSummary(String summary) { this.summary = summary; }
	public String getCategory() { return category; }
	public void setCategory(String category) { this.category = category; }
	public String getCoverImage() { return coverImage; }
	public void setCoverImage(String coverImage) { this.coverImage = coverImage; }
	public String getBlocks() { return blocks; }
	public void setBlocks(String blocks) { this.blocks = blocks; }
	public String getDraftTitle() { return draftTitle; }
	public void setDraftTitle(String draftTitle) { this.draftTitle = draftTitle; }
	public String getDraftSummary() { return draftSummary; }
	public void setDraftSummary(String draftSummary) { this.draftSummary = draftSummary; }
	public String getDraftBlocks() { return draftBlocks; }
	public void setDraftBlocks(String draftBlocks) { this.draftBlocks = draftBlocks; }
	public Status getDraftStatus() { return draftStatus; }
	public void setDraftStatus(Status draftStatus) { this.draftStatus = draftStatus; }
	public String getAuthorName() { return authorName; }
	public void setAuthorName(String authorName) { this.authorName = authorName; }
	public Long getCreatedBy() { return createdBy; }
	public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
	public Long getReviewerId() { return reviewerId; }
	public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
	public Instant getReviewedAt() { return reviewedAt; }
	public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
	public Status getStatus() { return status; }
	public void setStatus(Status status) { this.status = status; }
	public Instant getPublishedAt() { return publishedAt; }
	public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
	public String getReviewNote() { return reviewNote; }
	public void setReviewNote(String reviewNote) { this.reviewNote = reviewNote; }
	public String getMetaTitle() { return metaTitle; }
	public void setMetaTitle(String metaTitle) { this.metaTitle = metaTitle; }
	public String getMetaDescription() { return metaDescription; }
	public void setMetaDescription(String metaDescription) { this.metaDescription = metaDescription; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
	public Instant getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
