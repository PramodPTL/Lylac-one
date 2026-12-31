package com.lylac.erp.purchasing.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.purchasing.domain.PurchaseInvoice;

import jakarta.persistence.LockModeType;

public interface PurchaseInvoiceRepository extends JpaRepository<PurchaseInvoice, Long> {

	Optional<PurchaseInvoice> findByBusinessIdAndId(Integer businessId, Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from PurchaseInvoice i where i.businessId = :businessId and i.id = :id")
	Optional<PurchaseInvoice> lock(Integer businessId, Long id);

	@Query("select i from PurchaseInvoice i where i.businessId = :businessId and i.branchId = :branchId "
			+ "and (:supplierId is null or i.supplierId = :supplierId) and (:status is null or i.status = :status) "
			+ "order by i.invoiceDate desc, i.id desc")
	List<PurchaseInvoice> list(Integer businessId, Integer branchId, Long supplierId, String status, Pageable page);

	/** One page of the branch's purchase bills; the order comes from {@code page} (ADR 0050). */
	@Query("select i from PurchaseInvoice i where i.businessId = :businessId and i.branchId = :branchId "
			+ "and (:supplierId is null or i.supplierId = :supplierId) and (:status is null or i.status = :status) "
			+ "and (:q is null or lower(i.number) like :q or lower(i.supplierInvoiceNo) like :q) "
			+ "and i.invoiceDate between :from and :to")
	org.springframework.data.domain.Page<PurchaseInvoice> page(Integer businessId, Integer branchId, Long supplierId, String status, String q,
			java.time.LocalDate from, java.time.LocalDate to, Pageable page);

	@Query("select count(i) > 0 from PurchaseInvoice i where i.businessId = :businessId and i.supplierId = :supplierId "
			+ "and lower(i.supplierInvoiceNo) = lower(:no) and i.status <> 'CANCELLED' and (:exceptId is null or i.id <> :exceptId)")
	boolean duplicate(Integer businessId, Long supplierId, String no, Long exceptId);

	List<PurchaseInvoice> findByBusinessIdAndSupplierIdAndStatusOrderByInvoiceDateAsc(Integer businessId, Long supplierId,
			String status);

	@org.springframework.data.jpa.repository.Query("select i from PurchaseInvoice i where i.businessId = :businessId "
			+ "and i.status = 'RECEIVED' and (:supplierId is null or i.supplierId = :supplierId) order by i.invoiceDate, i.id")
	List<PurchaseInvoice> received(Integer businessId, Long supplierId);

	/** Whether a draft bill of the business has a line for the product. */
	@Query("select count(l) > 0 from PurchaseInvoice i join i.lines l where i.businessId = :businessId "
			+ "and i.status = 'DRAFT' and l.productId = :productId")
	boolean productInDraft(Integer businessId, Long productId);

	/** The received purchase lines that brought a batch into stock (GST fix plan E1). */
	@Query("select l from PurchaseInvoiceLine l join l.invoice i where i.businessId = :businessId and l.businessId = :businessId"
			+ " and l.batchId = :batchId and i.status = 'RECEIVED' order by l.id")
	List<com.lylac.erp.purchasing.domain.PurchaseInvoiceLine> receivedLinesOfBatch(Integer businessId, Long batchId);

	/** Received bills of one GST registration dated up to {@code to} that take input tax credit (GST fix plan B4). */
	@Query("select i from PurchaseInvoice i where i.businessId = :businessId and i.registrationId = :registrationId"
			+ " and i.status = 'RECEIVED' and i.itcStatus is not null and i.invoiceDate <= :to order by i.invoiceDate, i.id")
	List<PurchaseInvoice> creditBills(Integer businessId, Long registrationId, java.time.LocalDate to);
}
