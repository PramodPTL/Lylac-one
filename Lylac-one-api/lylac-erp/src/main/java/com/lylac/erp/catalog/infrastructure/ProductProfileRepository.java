package com.lylac.erp.catalog.infrastructure;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.catalog.domain.ProductProfile;

public interface ProductProfileRepository extends JpaRepository<ProductProfile, Long> {

	Optional<ProductProfile> findByBusinessIdAndProductId(Integer businessId, Long productId);

	List<ProductProfile> findByBusinessIdAndProductIdIn(Integer businessId, Collection<Long> productIds);

	/** The branch's products linked to these medicines of the shared list. */
	List<ProductProfile> findByBusinessIdAndStoreIdAndGlobalProductIdIn(Integer businessId, Integer storeId,
			Collection<Long> globalProductIds);
}
