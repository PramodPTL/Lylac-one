package com.lylac.erp.sales.infrastructure;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.sales.domain.SalesInvoice;

import jakarta.persistence.LockModeType;

public interface SalesInvoiceRepository extends JpaRepository<SalesInvoice, Long> {

	Optional<SalesInvoice> findByBusinessIdAndId(Integer businessId, Long id);

	List<SalesInvoice> findByBusinessIdAndIdIn(Integer businessId, java.util.Collection<Long> ids);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from SalesInvoice i where i.businessId = :businessId and i.id = :id")
	Optional<SalesInvoice> lock(Integer businessId, Long id);

	Optional<SalesInvoice> findByBusinessIdAndIdempotencyKey(Integer businessId, String idempotencyKey);

	Optional<SalesInvoice> findByBusinessIdAndOrderId(Integer businessId, Long orderId);

	/** One page of the branch's invoices; the order comes from {@code page} (ADR 0050). */
	@Query("select i from SalesInvoice i where i.businessId = :businessId and i.branchId = :branchId "
			+ "and (:channel is null or i.channel = :channel) and (:customerId is null or i.customerAccountId = :customerId) "
			+ "and (:number is null or lower(i.number) like :number) "
			+ "and i.invoiceDate between :from and :to")
	Page<SalesInvoice> list(Integer businessId, Integer branchId, String channel, Long customerId, String number,
			LocalDate from, LocalDate to, Pageable page);

	@Query("select coalesce(sum(p.amount), 0) from SalesPayment p where p.businessId = :businessId "
			+ "and p.method = 'CASH' and p.invoice.posSessionId = :sessionId")
	BigDecimal cashTakenIn(Integer businessId, Long sessionId);

	@Query("select i from SalesInvoice i where i.businessId = :businessId and i.creditAmount > 0 "
			+ "and (:customerId is null or i.customerAccountId = :customerId) order by i.invoiceDate, i.id")
	List<SalesInvoice> onCredit(Integer businessId, Long customerId);

	/** Lines of Schedule H1 (and X) medicines sold, for the H1 register (D18). */
	@Query("select l from SalesInvoiceLine l join fetch l.invoice i where l.businessId = :businessId and i.businessId = :businessId "
			+ "and i.branchId = :branchId and upper(l.drugSchedule) in ('H1', 'X') and i.invoiceDate between :from and :to "
			+ "order by i.invoiceDate, i.id, l.lineNo")
	List<com.lylac.erp.sales.domain.SalesInvoiceLine> scheduledLines(Integer businessId, Integer branchId, LocalDate from,
			LocalDate to);
}
