package com.lylac.erp.inventory.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.inventory.domain.StockTransfer;

import jakarta.persistence.LockModeType;

/** Stock transfers between the branches of a business (GST fix plan R4). */
public interface StockTransferRepository extends JpaRepository<StockTransfer, Long> {

	Optional<StockTransfer> findByBusinessIdAndId(Integer businessId, Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from StockTransfer t where t.businessId = :businessId and t.id = :id")
	Optional<StockTransfer> lock(Integer businessId, Long id);

	/** Transfers a branch sent or received, newest first. */
	@Query("select t from StockTransfer t where t.businessId = :businessId and (t.fromBranchId = :branchId"
			+ " or t.toBranchId = :branchId) order by t.transferDate desc, t.id desc")
	List<StockTransfer> ofBranch(Integer businessId, Integer branchId);

	/** Received tax-invoice transfers into one GSTIN up to a day, for GSTR-2B matching (GST fix plan B4). */
	@Query("select t from StockTransfer t where t.businessId = :businessId and t.toRegistrationId = :registrationId"
			+ " and t.status = 'RECEIVED' and t.itcStatus is not null and t.transferDate <= :to")
	List<StockTransfer> creditTransfers(Integer businessId, Long registrationId, java.time.LocalDate to);
}
