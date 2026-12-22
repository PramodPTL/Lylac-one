package com.lylac.erp.purchasing.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.purchasing.domain.ExpiryReturn;

import jakarta.persistence.LockModeType;

public interface ExpiryReturnRepository extends JpaRepository<ExpiryReturn, Long> {

	Optional<ExpiryReturn> findByBusinessIdAndId(Integer businessId, Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from ExpiryReturn r where r.businessId = :businessId and r.id = :id")
	Optional<ExpiryReturn> lock(Integer businessId, Long id);

	@Query("select r from ExpiryReturn r where r.businessId = :businessId and r.branchId = :branchId order by r.id desc")
	List<ExpiryReturn> list(Integer businessId, Integer branchId, Pageable page);
}
