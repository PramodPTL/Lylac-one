package com.lylac.erp.sales.infrastructure;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.sales.domain.SalesReturn;

import jakarta.persistence.LockModeType;

public interface SalesReturnRepository extends JpaRepository<SalesReturn, Long> {

	Optional<SalesReturn> findByBusinessIdAndId(Integer businessId, Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from SalesReturn r where r.businessId = :businessId and r.id = :id")
	Optional<SalesReturn> lock(Integer businessId, Long id);

	@Query("select r from SalesReturn r where r.businessId = :businessId and r.branchId = :branchId "
			+ "and (:status is null or r.status = :status) order by r.id desc")
	List<SalesReturn> list(Integer businessId, Integer branchId, String status, Pageable page);

	/** One page of the branch's returns; the order comes from {@code page} (ADR 0050). */
	@Query("select r from SalesReturn r where r.businessId = :businessId and r.branchId = :branchId "
			+ "and (:status is null or r.status = :status)")
	org.springframework.data.domain.Page<SalesReturn> page(Integer businessId, Integer branchId, String status, Pageable page);

	@Query("select coalesce(sum(r.total), 0) from SalesReturn r where r.businessId = :businessId "
			+ "and r.refundMethod = 'CASH' and r.posSessionId = :sessionId")
	BigDecimal cashRefundedIn(Integer businessId, Long sessionId);

	boolean existsByBusinessIdAndInvoiceIdAndStockQuarantinedByOrderTrue(Integer businessId, Long invoiceId);

	/** Credit notes to the customer's account, by invoice: they lower what the invoice still asks for. */
	@Query("select r.invoiceId, sum(r.total) from SalesReturn r where r.businessId = :businessId "
			+ "and r.refundMethod = 'CREDIT' group by r.invoiceId")
	List<Object[]> creditedByInvoice(Integer businessId);

	List<SalesReturn> findByBusinessIdAndInvoiceIdOrderByIdDesc(Integer businessId, Long invoiceId);
}
