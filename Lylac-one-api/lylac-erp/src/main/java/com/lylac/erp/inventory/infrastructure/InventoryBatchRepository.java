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
			+ "and (b.expiryDate is null or b.expiryDate < :expiringBefore) "
			+ "order by b.expiryDate asc nulls last, b.id asc")
	List<InventoryBatch> listBefore(Integer businessId, Integer branchId, Long productId, BatchStatus status,
			LocalDate expiringBefore, Pageable page);

	/** One page of a branch's batches; the order comes from {@code page} (ADR 0050). */
	@Query("select b from InventoryBatch b where b.businessId = :businessId and b.branchId = :branchId "
			+ "and (:productId is null or b.productId = :productId) and (:status is null or b.status = :status) "
			+ "and (b.expiryDate is null or b.expiryDate < :expiringBefore) "
			+ "and (:batchNo is null or lower(b.batchNo) like :batchNo)")
	org.springframework.data.domain.Page<InventoryBatch> pageBefore(Integer businessId, Integer branchId, Long productId,
			BatchStatus status, LocalDate expiringBefore, String batchNo, Pageable page);

	/**
	 * Batches of one product in a branch whose number contains {@code text} (upper case, "" for all): the exact
	 * number first, then those starting with it, the latest expiry first within each.
	 */
	@Query("select b from InventoryBatch b where b.businessId = :businessId and b.branchId = :branchId "
			+ "and b.productId = :productId and locate(:text, upper(b.batchNo)) > 0 "
			+ "order by case when upper(b.batchNo) = :text then 0 when locate(:text, upper(b.batchNo)) = 1 then 1 else 2 end, "
			+ "b.expiryDate desc nulls last, b.id desc")
	List<InventoryBatch> suggest(Integer businessId, Integer branchId, Long productId, String text, Pageable page);

	/**
	 * Batches of a branch, soonest expiry first, optionally of one product, one status, or expiring before
	 * a day. (PostgreSQL cannot type a date parameter tested only for null, so "no limit" is a far date.)
	 */
	default List<InventoryBatch> list(Integer businessId, Integer branchId, Long productId, BatchStatus status,
			LocalDate expiringBefore, Pageable page) {
		return listBefore(businessId, branchId, productId, status,
				expiringBefore == null ? LocalDate.of(9999, 12, 31) : expiringBefore, page);
	}

	@Query("select distinct b.productId from InventoryBatch b where b.businessId = :businessId and b.branchId = :branchId "
			+ "and b.expiryDate < :day and b.status = com.lylac.erp.inventory.domain.BatchStatus.ACTIVE")
	List<Long> productsWithExpiredBatches(Integer businessId, Integer branchId, LocalDate day);
}
