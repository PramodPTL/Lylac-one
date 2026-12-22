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

import com.lylac.erp.payments.domain.PaymentAllocation;

public interface PaymentAllocationRepository extends JpaRepository<PaymentAllocation, Long> {

	List<PaymentAllocation> findByBusinessIdAndPaymentIdOrderByIdAsc(Integer businessId, Long paymentId);

	@Query("select coalesce(sum(a.amount), 0) from PaymentAllocation a where a.businessId = :businessId "
			+ "and a.documentType = :documentType and a.documentId = :documentId and a.reversed = false")
	BigDecimal allocatedTo(Integer businessId, String documentType, Long documentId);

	@Query("select a.documentId, sum(a.amount) from PaymentAllocation a where a.businessId = :businessId "
			+ "and a.documentType = :documentType and a.reversed = false group by a.documentId")
	List<Object[]> allocatedByDocument(Integer businessId, String documentType);
}
