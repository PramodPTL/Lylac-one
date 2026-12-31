package com.lylac.erp.purchasing.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.purchasing.domain.ItcReversal;

/** Input tax credit reversals of a business (GST fix plan E1, E2). */
public interface ItcReversalRepository extends JpaRepository<ItcReversal, Long> {

	Optional<ItcReversal> findByBusinessIdAndSourceKey(Integer businessId, String sourceKey);

	List<ItcReversal> findByBusinessIdAndBatchId(Integer businessId, Long batchId);

	List<ItcReversal> findByBusinessIdAndBranchIdOrderByIdDesc(Integer businessId, Integer branchId);
}
