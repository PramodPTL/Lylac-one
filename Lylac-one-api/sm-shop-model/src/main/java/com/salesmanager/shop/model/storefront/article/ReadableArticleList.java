package com.salesmanager.shop.model.storefront.article;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A page of published articles, without bodies. */
public class ReadableArticleList implements Serializable {

	private static final long serialVersionUID = 1L;

	private List<ReadableArticleCard> articles = new ArrayList<>();
	private long recordsTotal;
	private int totalPages;

	public List<ReadableArticleCard> getArticles() { return articles; }
	public void setArticles(List<ReadableArticleCard> articles) { this.articles = articles; }
	public long getRecordsTotal() { return recordsTotal; }
	public void setRecordsTotal(long recordsTotal) { this.recordsTotal = recordsTotal; }
	public int getTotalPages() { return totalPages; }
	public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
}
