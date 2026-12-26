package com.salesmanager.shop.model.storefront.article;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** An article as the library's editors see it, with its working copy and review state. */
public class ReadableStaffArticle implements Serializable {

	private static final long serialVersionUID = 1L;

	private Long id;
	private String slug;
	private String status;
	private String title;
	private String summary;
	private String category;
	private String cover;
	private tools.jackson.databind.JsonNode blocks;
	private String author;
	private Long reviewerId;
	private String reviewerName;
	private String reviewedAt;
	private String publishedAt;
	private String updatedAt;
	private boolean dueForReview;
	private boolean hidden;
	private String draftStatus;
	private String draftTitle;
	private String draftSummary;
	private tools.jackson.databind.JsonNode draftBlocks;
	private String reviewNote;
	private String metaTitle;
	private String metaDescription;
	private boolean mine;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public String getSlug() { return slug; }
	public void setSlug(String slug) { this.slug = slug; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getTitle() { return title; }
	public void setTitle(String title) { this.title = title; }
	public String getSummary() { return summary; }
	public void setSummary(String summary) { this.summary = summary; }
	public String getCategory() { return category; }
	public void setCategory(String category) { this.category = category; }
	public String getCover() { return cover; }
	public void setCover(String cover) { this.cover = cover; }
	public tools.jackson.databind.JsonNode getBlocks() { return blocks; }
	public void setBlocks(tools.jackson.databind.JsonNode blocks) { this.blocks = blocks; }
	public String getAuthor() { return author; }
	public void setAuthor(String author) { this.author = author; }
	public Long getReviewerId() { return reviewerId; }
	public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
	public String getReviewerName() { return reviewerName; }
	public void setReviewerName(String reviewerName) { this.reviewerName = reviewerName; }
	public String getReviewedAt() { return reviewedAt; }
	public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
	public String getPublishedAt() { return publishedAt; }
	public void setPublishedAt(String publishedAt) { this.publishedAt = publishedAt; }
	public String getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
	public boolean isDueForReview() { return dueForReview; }
	public void setDueForReview(boolean dueForReview) { this.dueForReview = dueForReview; }
	public boolean isHidden() { return hidden; }
	public void setHidden(boolean hidden) { this.hidden = hidden; }
	public String getDraftStatus() { return draftStatus; }
	public void setDraftStatus(String draftStatus) { this.draftStatus = draftStatus; }
	public String getDraftTitle() { return draftTitle; }
	public void setDraftTitle(String draftTitle) { this.draftTitle = draftTitle; }
	public String getDraftSummary() { return draftSummary; }
	public void setDraftSummary(String draftSummary) { this.draftSummary = draftSummary; }
	public tools.jackson.databind.JsonNode getDraftBlocks() { return draftBlocks; }
	public void setDraftBlocks(tools.jackson.databind.JsonNode draftBlocks) { this.draftBlocks = draftBlocks; }
	public String getReviewNote() { return reviewNote; }
	public void setReviewNote(String reviewNote) { this.reviewNote = reviewNote; }
	public String getMetaTitle() { return metaTitle; }
	public void setMetaTitle(String metaTitle) { this.metaTitle = metaTitle; }
	public String getMetaDescription() { return metaDescription; }
	public void setMetaDescription(String metaDescription) { this.metaDescription = metaDescription; }
	public boolean isMine() { return mine; }
	public void setMine(boolean mine) { this.mine = mine; }
}
