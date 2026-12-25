package com.salesmanager.core.business.repositories.storefront.review;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.salesmanager.core.model.storefront.review.ReviewModeration;

public interface ReviewModerationRepository extends JpaRepository<ReviewModeration, Long> {

	List<ReviewModeration> findByKindAndReviewIdOrderByCreatedAtDesc(ReviewModeration.Kind kind, Long reviewId);
}
