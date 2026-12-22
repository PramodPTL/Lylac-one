package com.lylac.erp.imports.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.imports.domain.ImportJob;

import jakarta.persistence.LockModeType;

public interface ImportJobRepository extends JpaRepository<ImportJob, Long> {

	Optional<ImportJob> findByBusinessIdAndId(Integer businessId, Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select j from ImportJob j where j.businessId = :businessId and j.id = :id")
	Optional<ImportJob> lock(Integer businessId, Long id);

	@Query("select j from ImportJob j where j.businessId = :businessId and j.branchId = :branchId order by j.id desc")
	List<ImportJob> list(Integer businessId, Integer branchId, Pageable page);
}
