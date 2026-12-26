package com.salesmanager.shop.model.storefront.article;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** An article in a list (storefront plan §8.10): no body. */
public class ReadableArticleCard implements Serializable {

	private static final long serialVersionUID = 1L;

	private Long id;
	private String slug;
	private String title;
	private String summary;
	private String category;
	private String cover;
	private int readingMinutes;
	private ReadableArticleReviewer reviewer;
	private String publishedAt;
	private String canonicalPath;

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
	public int getReadingMinutes() { return readingMinutes; }
	public void setReadingMinutes(int readingMinutes) { this.readingMinutes = readingMinutes; }
	public ReadableArticleReviewer getReviewer() { return reviewer; }
	public void setReviewer(ReadableArticleReviewer reviewer) { this.reviewer = reviewer; }
	public String getPublishedAt() { return publishedAt; }
	public void setPublishedAt(String publishedAt) { this.publishedAt = publishedAt; }
	public String getCanonicalPath() { return canonicalPath; }
	public void setCanonicalPath(String canonicalPath) { this.canonicalPath = canonicalPath; }
}
