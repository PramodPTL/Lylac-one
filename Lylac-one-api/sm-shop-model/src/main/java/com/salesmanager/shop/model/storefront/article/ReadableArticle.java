package com.salesmanager.shop.model.storefront.article;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A published article (storefront plan §11.4). Blocks are plain text in JSON; never HTML. */
public class ReadableArticle implements Serializable {

	private static final long serialVersionUID = 1L;

	private Long id;
	private String slug;
	private String title;
	private String summary;
	private String category;
	private String cover;
	private tools.jackson.databind.JsonNode blocks;
	private String author;
	private ReadableArticleReviewer reviewer;
	private String publishedAt;
	private String reviewedAt;
	private int readingMinutes;
	private String canonicalPath;
	private String metaTitle;
	private String metaDescription;
	private List<ReadableArticleCard> related = new ArrayList<>();

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public String getSlug() { return slug; }
	public void setSlug(String slug) { this.slug = slug; }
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
	public ReadableArticleReviewer getReviewer() { return reviewer; }
	public void setReviewer(ReadableArticleReviewer reviewer) { this.reviewer = reviewer; }
	public String getPublishedAt() { return publishedAt; }
	public void setPublishedAt(String publishedAt) { this.publishedAt = publishedAt; }
	public String getReviewedAt() { return reviewedAt; }
	public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
	public int getReadingMinutes() { return readingMinutes; }
	public void setReadingMinutes(int readingMinutes) { this.readingMinutes = readingMinutes; }
	public String getCanonicalPath() { return canonicalPath; }
	public void setCanonicalPath(String canonicalPath) { this.canonicalPath = canonicalPath; }
	public String getMetaTitle() { return metaTitle; }
	public void setMetaTitle(String metaTitle) { this.metaTitle = metaTitle; }
	public String getMetaDescription() { return metaDescription; }
	public void setMetaDescription(String metaDescription) { this.metaDescription = metaDescription; }
	public List<ReadableArticleCard> getRelated() { return related; }
	public void setRelated(List<ReadableArticleCard> related) { this.related = related; }
}
