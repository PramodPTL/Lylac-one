package com.salesmanager.core.business.repositories.storefront.review;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.storefront.review.ReviewReport;

public interface ReviewReportRepository extends JpaRepository<ReviewReport, Long> {

	boolean existsByStoreReviewIdAndReporterCustomerId(Long storeReviewId, Long customerId);

	boolean existsByStoreReviewIdAndReporterUserId(Long storeReviewId, Long userId);

	boolean existsByProductReviewIdAndReporterCustomerId(Long productReviewId, Long customerId);

	boolean existsByProductReviewIdAndReporterUserId(Long productReviewId, Long userId);

	@Query("select count(r) from ReviewReport r where r.storeReviewId = ?1 and r.reporterCustomerId is not null")
	long customerReportsOfStoreReview(Long storeReviewId);

	@Query("select count(r) from ReviewReport r where r.productReviewId = ?1 and r.reporterCustomerId is not null")
	long customerReportsOfProductReview(Long productReviewId);

	long countByStoreReviewId(Long storeReviewId);

	long countByProductReviewId(Long productReviewId);

	@org.springframework.data.jpa.repository.Modifying
	@Query("delete from ReviewReport r where r.storeReviewId = ?1")
	int deleteByStoreReviewId(Long storeReviewId);

	@org.springframework.data.jpa.repository.Modifying
	@Query("delete from ReviewReport r where r.productReviewId = ?1")
	int deleteByProductReviewId(Long productReviewId);

	@org.springframework.data.jpa.repository.Modifying
	@Query("delete from ReviewReport r where r.reporterCustomerId = ?1")
	int deleteByReporterCustomerId(Long customerId);
}
