package com.salesmanager.shop.model.storefront.review;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A pharmacy's rating: the average (left out under 3 reviews), the count and how many gave each star, 1 to 5. */
public class ReadableReviewSummary implements Serializable {

	private static final long serialVersionUID = 1L;

	private java.math.BigDecimal average;
	private int count;
	private List<Integer> stars = new ArrayList<>();

	public java.math.BigDecimal getAverage() { return average; }
	public void setAverage(java.math.BigDecimal average) { this.average = average; }
	public int getCount() { return count; }
	public void setCount(int count) { this.count = count; }
	public List<Integer> getStars() { return stars; }
	public void setStars(List<Integer> stars) { this.stars = stars; }
}
