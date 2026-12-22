package com.lylac.erp.inventory.infrastructure;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.inventory.domain.BatchStatus;
import com.lylac.erp.inventory.domain.InventoryBatch;

public interface InventoryBatchRepository extends JpaRepository<InventoryBatch, Long> {

	Optional<InventoryBatch> findByBusinessIdAndId(Integer businessId, Long id);

	List<InventoryBatch> findByBusinessIdAndIdIn(Integer businessId, Collection<Long> ids);

	Optional<InventoryBatch> findByBusinessIdAndBranchIdAndProductIdAndBatchNo(Integer businessId, Integer branchId,
			Long productId, String batchNo);

	List<InventoryBatch> findByBusinessIdAndBranchIdAndProductIdOrderByExpiryDateAscIdAsc(Integer businessId,
			Integer branchId, Long productId);

	@Query("select b from InventoryBatch b where b.businessId = :businessId and b.branchId = :branchId "
			+ "and (:productId is null or b.productId = :productId) and (:status is null or b.status = :status) "
			+ "and (:expiringBefore is null or b.expiryDate < :expiringBefore) "
			+ "order by b.expiryDate asc nulls last, b.id asc")
	List<InventoryBatch> list(Integer businessId, Integer branchId, Long productId, BatchStatus status,
			LocalDate expiringBefore, Pageable page);

	@Query("select distinct b.productId from InventoryBatch b where b.businessId = :businessId and b.branchId = :branchId "
			+ "and b.expiryDate < :day and b.status = com.lylac.erp.inventory.domain.BatchStatus.ACTIVE")
	List<Long> productsWithExpiredBatches(Integer businessId, Integer branchId, LocalDate day);
}
