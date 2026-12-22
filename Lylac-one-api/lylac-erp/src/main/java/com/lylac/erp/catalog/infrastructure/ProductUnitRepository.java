package com.lylac.erp.catalog.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.catalog.domain.ProductUnit;

public interface ProductUnitRepository extends JpaRepository<ProductUnit, Long> {

	List<ProductUnit> findByBusinessIdAndProductIdOrderByFactorAsc(Integer businessId, Long productId);

	Optional<ProductUnit> findByBusinessIdAndId(Integer businessId, Long id);

	Optional<ProductUnit> findByBusinessIdAndBarcode(Integer businessId, String barcode);
}
