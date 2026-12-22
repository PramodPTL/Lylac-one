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

	List<PurchaseReturn> findByBusinessIdAndInvoiceIdOrderByIdAsc(Integer businessId, Long invoiceId);
}
