package com.lylac.erp.inventory.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.inventory.domain.InventoryMovement;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long> {

	Optional<InventoryMovement> findByBusinessIdAndIdempotencyKey(Integer businessId, String idempotencyKey);

	boolean existsByBusinessIdAndBranchIdAndProductId(Integer businessId, Integer branchId, Long productId);

	@Query("select m from InventoryMovement m where m.businessId = :businessId and m.branchId = :branchId "
			+ "and (:productId is null or m.productId = :productId) and (:batchId is null or m.batchId = :batchId) "
			+ "order by m.id desc")
	List<InventoryMovement> list(Integer businessId, Integer branchId, Long productId, Long batchId, Pageable page);

	/** One page of a branch's movements; the order comes from {@code page} (ADR 0050). */
	@Query("select m from InventoryMovement m where m.businessId = :businessId and m.branchId = :branchId "
			+ "and (:productId is null or m.productId = :productId) and (:batchId is null or m.batchId = :batchId) "
			+ "and (:type is null or m.type = :type)")
	org.springframework.data.domain.Page<InventoryMovement> page(Integer businessId, Integer branchId, Long productId, Long batchId,
			com.lylac.erp.inventory.domain.MovementType type, Pageable page);

	@Query("select coalesce(sum(m.onHandChange), 0) from InventoryMovement m where m.businessId = :businessId "
			+ "and m.batchId = :batchId")
	long sumOnHand(Integer businessId, Long batchId);

	@Query("select coalesce(sum(m.reservedChange), 0) from InventoryMovement m where m.businessId = :businessId "
			+ "and m.batchId = :batchId")
	long sumReserved(Integer businessId, Long batchId);

	@Query("select coalesce(sum(m.quarantinedChange), 0) from InventoryMovement m where m.businessId = :businessId "
			+ "and m.batchId = :batchId")
	long sumQuarantined(Integer businessId, Long batchId);
}
