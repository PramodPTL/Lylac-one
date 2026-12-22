package com.lylac.erp.payments.infrastructure;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

import com.lylac.erp.payments.domain.Payment;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

	Optional<Payment> findByBusinessIdAndId(Integer businessId, Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Payment p where p.businessId = :businessId and p.id = :id")
	Optional<Payment> lock(Integer businessId, Long id);

	Optional<Payment> findByBusinessIdAndIdempotencyKey(Integer businessId, String idempotencyKey);

	@Query("select p from Payment p where p.businessId = :businessId and p.branchId = :branchId "
			+ "and (:partyType is null or p.partyType = :partyType) and (:partyId is null or p.partyId = :partyId) "
			+ "and p.paymentDate between :from and :to order by p.paymentDate desc, p.id desc")
	List<Payment> list(Integer businessId, Integer branchId, String partyType, Long partyId, LocalDate from, LocalDate to,
			Pageable page);
}
