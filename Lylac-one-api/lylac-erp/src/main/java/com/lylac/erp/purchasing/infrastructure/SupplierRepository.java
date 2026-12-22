package com.lylac.erp.purchasing.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.purchasing.domain.Supplier;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

	List<Supplier> findByBusinessIdOrderByNameAsc(Integer businessId);

	Optional<Supplier> findByBusinessIdAndId(Integer businessId, Long id);

	Optional<Supplier> findByBusinessIdAndGstin(Integer businessId, String gstin);
}
