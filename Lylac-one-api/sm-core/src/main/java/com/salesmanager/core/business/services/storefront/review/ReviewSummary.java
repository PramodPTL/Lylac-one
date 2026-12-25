package com.salesmanager.core.business.services.storefront.review;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.salesmanager.core.model.storefront.review.StoreReview;

/**
 * A pharmacy's rating (storefront plan §8.9 and §9.3): from published reviews only, the newest per
 * customer, worked out from the rows each time. With fewer than three the average is left out, so
 * one review is not shown as the pharmacy's rating.
 */
public record ReviewSummary(BigDecimal average, int count, int[] stars) {

	public static final int MINIMUM_FOR_AVERAGE = 3;

	/** {@code newestFirst} must be the store's published reviews, newest first. */
	public static ReviewSummary of(List<StoreReview> newestFirst) {
		int[] stars = new int[5];
		Set<Long> seen = new HashSet<>();
		int count = 0;
		int total = 0;
		for (StoreReview review : newestFirst) {
			if (review.getCustomerId() != null && !seen.add(review.getCustomerId())) {
				continue;
			}
			int rating = review.getRating();
			stars[rating - 1]++;
			total += rating;
			count++;
		}
		BigDecimal average = count < MINIMUM_FOR_AVERAGE ? null
				: BigDecimal.valueOf(total).divide(BigDecimal.valueOf(count), 1, RoundingMode.HALF_UP);
		return new ReviewSummary(average, count, stars);
	}
}
