package com.lylac.erp.inventory.infrastructure;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.common.tenant.PlatformQuery;

import jakarta.persistence.LockModeType;
import com.lylac.erp.inventory.domain.ReservationStatus;
import com.lylac.erp.inventory.domain.StockReservation;

public interface StockReservationRepository extends JpaRepository<StockReservation, Long> {

	List<StockReservation> findByBusinessIdAndOrderIdOrderByIdAsc(Integer businessId, Long orderId);

	List<StockReservation> findByBusinessIdAndOrderIdAndStatusOrderByIdAsc(Integer businessId, Long orderId,
			ReservationStatus status);

	List<StockReservation> findByBusinessIdAndOrderIdAndProductIdAndStatusNot(Integer businessId, Long orderId,
			Long productId, ReservationStatus status);

	/** One page of a branch's reservations of a status; the order comes from {@code page} (ADR 0050). */
	org.springframework.data.domain.Page<StockReservation> findByBusinessIdAndBranchIdAndStatus(Integer businessId, Integer branchId,
			com.lylac.erp.inventory.domain.ReservationStatus status, org.springframework.data.domain.Pageable page);

	List<StockReservation> findByBusinessIdAndBranchIdAndStatusOrderByIdDesc(Integer businessId, Integer branchId,
			ReservationStatus status, Pageable page);

	/** The reservation, row-locked, so two releases or a release and a sale of it run one after the other. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from StockReservation r where r.businessId = :businessId and r.id = :id")
	Optional<StockReservation> lock(Integer businessId, Long id);

	/** Unconfirmed reservations past their deadline, in every business (the expiry job, D7). */
	@PlatformQuery("the reservation expiry job runs for every business")
	@Query("select r from StockReservation r where r.status = com.lylac.erp.inventory.domain.ReservationStatus.ACTIVE "
			+ "and r.expiresAt is not null and r.expiresAt < :now order by r.businessId, r.orderId")
	List<StockReservation> expired(Instant now, Pageable page);
}
