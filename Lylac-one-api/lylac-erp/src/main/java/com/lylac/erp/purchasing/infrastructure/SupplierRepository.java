package com.lylac.erp.purchasing.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.purchasing.domain.Supplier;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

	List<Supplier> findByBusinessIdOrderByNameAsc(Integer businessId);

	/** One page of the business's suppliers matching {@code q} (name, phone or GSTIN); order from {@code page} (ADR 0050). */
	@org.springframework.data.jpa.repository.Query("select s from Supplier s where s.businessId = :businessId and (:q is null "
			+ "or lower(s.name) like :q or s.phone like :q or lower(s.gstin) like :q)")
	org.springframework.data.domain.Page<Supplier> page(Integer businessId, String q, org.springframework.data.domain.Pageable page);

	Optional<Supplier> findByBusinessIdAndId(Integer businessId, Long id);

	Optional<Supplier> findByBusinessIdAndGstin(Integer businessId, String gstin);
}
