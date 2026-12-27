package com.lylac.erp.inventory.infrastructure;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.inventory.domain.InventoryBalance;

import jakarta.persistence.LockModeType;

public interface InventoryBalanceRepository extends JpaRepository<InventoryBalance, Long> {

	Optional<InventoryBalance> findByBusinessIdAndBatchId(Integer businessId, Long batchId);

	List<InventoryBalance> findByBusinessIdAndBatchIdIn(Integer businessId, Collection<Long> batchIds);

	/** Locks balances in batch id order, so two writers never deadlock on each other (plan V2.5). */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select b from InventoryBalance b where b.businessId = :businessId and b.batchId in :batchIds order by b.batchId")
	List<InventoryBalance> lockByBatchIds(Integer businessId, Collection<Long> batchIds);

	/** Locks every balance of a product in a branch, in batch id order (reservations and FEFO). */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select b from InventoryBalance b where b.businessId = :businessId and b.branchId = :branchId "
			+ "and b.productId = :productId order by b.batchId")
	List<InventoryBalance> lockProduct(Integer businessId, Integer branchId, Long productId);

	@Query("select b from InventoryBalance b where b.businessId = :businessId and b.branchId = :branchId "
			+ "and b.productId = :productId order by b.batchId")
	List<InventoryBalance> ofProduct(Integer businessId, Integer branchId, Long productId);

	/** Available (on hand minus reserved) of sellable batches: active and not expired. */
	@Query("select coalesce(sum(b.onHand - b.reserved), 0) from InventoryBalance b, InventoryBatch t "
			+ "where t.id = b.batchId and b.businessId = :businessId and t.businessId = :businessId "
			+ "and b.branchId = :branchId and b.productId = :productId "
			+ "and t.status = com.lylac.erp.inventory.domain.BatchStatus.ACTIVE "
			+ "and (t.expiryDate is null or t.expiryDate >= :day)")
	long sellableAvailable(Integer businessId, Integer branchId, Long productId, LocalDate day);

	/** Batches of the products that can be sold now, each with what is available of it: [batch, quantity]. */
	@Query("select t, b.onHand - b.reserved from InventoryBalance b, InventoryBatch t "
			+ "where t.id = b.batchId and b.businessId = :businessId and t.businessId = :businessId "
			+ "and b.branchId = :branchId and b.productId in :productIds and b.onHand > b.reserved "
			+ "and t.status = com.lylac.erp.inventory.domain.BatchStatus.ACTIVE "
			+ "and (t.expiryDate is null or t.expiryDate >= :day)")
	List<Object[]> sellableBatches(Integer businessId, Integer branchId, Collection<Long> productIds, LocalDate day);

	/** Per product totals of a branch: on hand, reserved, quarantined, sellable available. */
	@Query("select b.productId, sum(b.onHand), sum(b.reserved), sum(b.quarantined), "
			+ "sum(case when t.status = com.lylac.erp.inventory.domain.BatchStatus.ACTIVE "
			+ "and (t.expiryDate is null or t.expiryDate >= :day) then b.onHand - b.reserved else 0 end) "
			+ "from InventoryBalance b, InventoryBatch t where t.id = b.batchId and b.businessId = :businessId "
			+ "and t.businessId = :businessId and b.branchId = :branchId group by b.productId")
	List<Object[]> totalsByProduct(Integer businessId, Integer branchId, LocalDate day);
}
