package com.salesmanager.shop.model.storefront.article;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** An article as Lylac-One's editors write it (storefront plan §11.4). */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PersistableArticle implements Serializable {

	private static final long serialVersionUID = 1L;

	private String slug;
	private String title;
	private String summary;
	private String category;
	private String cover;
	private tools.jackson.databind.JsonNode blocks;
	private String author;
	private String metaTitle;
	private String metaDescription;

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
	public String getMetaTitle() { return metaTitle; }
	public void setMetaTitle(String metaTitle) { this.metaTitle = metaTitle; }
	public String getMetaDescription() { return metaDescription; }
	public void setMetaDescription(String metaDescription) { this.metaDescription = metaDescription; }
}
