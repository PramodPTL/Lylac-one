package com.lylac.erp.inventory.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.inventory.domain.StockCount;

public interface StockCountRepository extends JpaRepository<StockCount, Long> {

	Optional<StockCount> findByBusinessIdAndId(Integer businessId, Long id);

	List<StockCount> findByBusinessIdAndBranchIdOrderByIdDesc(Integer businessId, Integer branchId, Pageable page);
}
