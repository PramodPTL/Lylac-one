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

	@Query("select count(i) > 0 from PurchaseInvoice i where i.businessId = :businessId and i.supplierId = :supplierId "
			+ "and lower(i.supplierInvoiceNo) = lower(:no) and i.status <> 'CANCELLED' and (:exceptId is null or i.id <> :exceptId)")
	boolean duplicate(Integer businessId, Long supplierId, String no, Long exceptId);

	List<PurchaseInvoice> findByBusinessIdAndSupplierIdAndStatusOrderByInvoiceDateAsc(Integer businessId, Long supplierId,
			String status);

	@org.springframework.data.jpa.repository.Query("select i from PurchaseInvoice i where i.businessId = :businessId "
			+ "and i.status = 'RECEIVED' and (:supplierId is null or i.supplierId = :supplierId) order by i.invoiceDate, i.id")
	List<PurchaseInvoice> received(Integer businessId, Long supplierId);
}
