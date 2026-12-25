package com.salesmanager.core.business.repositories.storefront.review;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.storefront.review.ProductReviewDetail;
import com.salesmanager.core.model.storefront.review.ReviewStatus;

public interface ProductReviewDetailRepository extends JpaRepository<ProductReviewDetail, Long> {

	List<ProductReviewDetail> findByReviewIdIn(Collection<Long> reviewIds);

	List<ProductReviewDetail> findByOrderId(Long orderId);

	Page<ProductReviewDetail> findByMerchantIdOrderByCreatedAtDesc(Integer merchantId, Pageable page);

	Page<ProductReviewDetail> findByMerchantIdAndStatusOrderByCreatedAtDesc(Integer merchantId, ReviewStatus status,
			Pageable page);

	Page<ProductReviewDetail> findByStatusOrderByCreatedAtDesc(ReviewStatus status, Pageable page);

	@Query("select count(d) from ProductReviewDetail d, com.salesmanager.core.model.catalog.product.review.ProductReview p"
			+ " where p.id = d.reviewId and p.customer.id = ?1 and (d.createdAt >= ?2 or d.editedAt >= ?2)")
	long writesSince(Long customerId, java.time.Instant since);

	/** Ratings of the product's published reviews with a delivered order behind them. */
	@Query("select p.reviewRating from ProductReviewDetail d, com.salesmanager.core.model.catalog.product.review.ProductReview p"
			+ " where p.id = d.reviewId and p.product.id = ?1"
			+ " and d.status = com.salesmanager.core.model.storefront.review.ReviewStatus.PUBLISHED")
	List<Double> publishedRatings(Long productId);
}
