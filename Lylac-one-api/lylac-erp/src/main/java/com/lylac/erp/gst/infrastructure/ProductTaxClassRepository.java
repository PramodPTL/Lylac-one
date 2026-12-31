package com.lylac.erp.gst.infrastructure;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.gst.domain.ProductTaxClass;

/** Which tax class each product of a business belongs to, newest first. */
public interface ProductTaxClassRepository extends JpaRepository<ProductTaxClass, Long> {

	List<ProductTaxClass> findByBusinessIdAndProductIdOrderByEffectiveFromDesc(Integer businessId, Long productId);

	List<ProductTaxClass> findByBusinessIdAndProductIdInOrderByEffectiveFromDesc(Integer businessId,
			Collection<Long> productIds);

	List<ProductTaxClass> findByBusinessIdOrderByProductIdAscEffectiveFromDesc(Integer businessId);
}
