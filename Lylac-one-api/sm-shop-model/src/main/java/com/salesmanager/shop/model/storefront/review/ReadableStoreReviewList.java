package com.salesmanager.shop.model.storefront.review;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A page of a pharmacy's published reviews with its rating (storefront plan §11.4). */
public class ReadableStoreReviewList implements Serializable {

	private static final long serialVersionUID = 1L;

	private ReadableReviewSummary summary;
	private List<com.salesmanager.shop.model.catalog.product.ReadablePublicReview> reviews = new ArrayList<>();
	private long recordsTotal;
	private int totalPages;

	public ReadableReviewSummary getSummary() { return summary; }
	public void setSummary(ReadableReviewSummary summary) { this.summary = summary; }
	public List<com.salesmanager.shop.model.catalog.product.ReadablePublicReview> getReviews() { return reviews; }
	public void setReviews(List<com.salesmanager.shop.model.catalog.product.ReadablePublicReview> reviews) { this.reviews = reviews; }
	public long getRecordsTotal() { return recordsTotal; }
	public void setRecordsTotal(long recordsTotal) { this.recordsTotal = recordsTotal; }
	public int getTotalPages() { return totalPages; }
	public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
}
