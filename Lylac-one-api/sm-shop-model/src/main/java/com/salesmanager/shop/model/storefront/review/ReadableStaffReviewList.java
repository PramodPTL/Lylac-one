package com.salesmanager.shop.model.storefront.review;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A page of reviews for staff (storefront plan §11.3). */
public class ReadableStaffReviewList implements Serializable {

	private static final long serialVersionUID = 1L;

	private List<ReadableStaffReview> reviews = new ArrayList<>();
	private long recordsTotal;
	private int totalPages;

	public List<ReadableStaffReview> getReviews() { return reviews; }
	public void setReviews(List<ReadableStaffReview> reviews) { this.reviews = reviews; }
	public long getRecordsTotal() { return recordsTotal; }
	public void setRecordsTotal(long recordsTotal) { this.recordsTotal = recordsTotal; }
	public int getTotalPages() { return totalPages; }
	public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
}
