package com.salesmanager.core.business.repositories.storefront.review;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.storefront.review.ReviewStatus;
import com.salesmanager.core.model.storefront.review.StoreReview;

public interface StoreReviewRepository extends JpaRepository<StoreReview, Long> {

	Optional<StoreReview> findByOrderId(Long orderId);

	Optional<StoreReview> findByIdAndMerchantId(Long id, Integer merchantId);

	List<StoreReview> findByOrderIdIn(List<Long> orderIds);

	Page<StoreReview> findByMerchantIdAndStatusOrderByCreatedAtDesc(Integer merchantId, ReviewStatus status,
			Pageable page);

	Page<StoreReview> findByMerchantIdAndStatusAndRatingOrderByCreatedAtDesc(Integer merchantId,
			ReviewStatus status, Integer rating, Pageable page);

	Page<StoreReview> findByMerchantIdOrderByCreatedAtDesc(Integer merchantId, Pageable page);

	Page<StoreReview> findByStatusOrderByCreatedAtDesc(ReviewStatus status, Pageable page);

	/** Every published review of a store, newest first, for the summary. */
	List<StoreReview> findByMerchantIdAndStatusOrderByCreatedAtDesc(Integer merchantId, ReviewStatus status);

	@Query("select count(r) from StoreReview r where r.customerId = ?1 and (r.createdAt >= ?2 or r.editedAt >= ?2)")
	long writesSince(Long customerId, java.time.Instant since);

	@Modifying
	@Query("delete from StoreReview r where r.customerId = ?1")
	int deleteByCustomerId(Long customerId);
}
