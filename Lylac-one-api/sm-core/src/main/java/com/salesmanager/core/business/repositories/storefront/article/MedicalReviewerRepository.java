package com.salesmanager.core.business.repositories.storefront.article;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.salesmanager.core.model.storefront.article.MedicalReviewer;

public interface MedicalReviewerRepository extends JpaRepository<MedicalReviewer, Long> {

	List<MedicalReviewer> findAllByOrderByNameAsc();
}
