package com.lylac.erp.purchasing.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.purchasing.domain.PurchaseReturn;

public interface PurchaseReturnRepository extends JpaRepository<PurchaseReturn, Long> {

	Optional<PurchaseReturn> findByBusinessIdAndId(Integer businessId, Long id);

	@Query("select r from PurchaseReturn r where r.businessId = :businessId and r.branchId = :branchId "
			+ "order by r.returnDate desc, r.id desc")
	List<PurchaseReturn> list(Integer businessId, Integer branchId, Pageable page);

	/** One page of the branch's returns to suppliers; the order comes from {@code page} (ADR 0050). */
	@Query("select r from PurchaseReturn r where r.businessId = :businessId and r.branchId = :branchId "
			+ "and (:supplierId is null or r.supplierId = :supplierId)")
	org.springframework.data.domain.Page<PurchaseReturn> page(Integer businessId, Integer branchId, Long supplierId, Pageable page);

	List<PurchaseReturn> findByBusinessIdAndInvoiceIdOrderByIdAsc(Integer businessId, Long invoiceId);

	@Query("select r.invoiceId, sum(r.total) from PurchaseReturn r where r.businessId = :businessId group by r.invoiceId")
	List<Object[]> returnedByInvoice(Integer businessId);
}
