package com.salesmanager.shop.model.storefront.article;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A page of library articles for its editors. */
public class ReadableStaffArticleList implements Serializable {

	private static final long serialVersionUID = 1L;

	private List<ReadableStaffArticle> articles = new ArrayList<>();
	private long recordsTotal;
	private int totalPages;

	public List<ReadableStaffArticle> getArticles() { return articles; }
	public void setArticles(List<ReadableStaffArticle> articles) { this.articles = articles; }
	public long getRecordsTotal() { return recordsTotal; }
	public void setRecordsTotal(long recordsTotal) { this.recordsTotal = recordsTotal; }
	public int getTotalPages() { return totalPages; }
	public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
}
