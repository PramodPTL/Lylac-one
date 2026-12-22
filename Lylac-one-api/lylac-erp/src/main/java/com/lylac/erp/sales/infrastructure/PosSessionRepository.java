package com.lylac.erp.sales.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.sales.domain.PosSession;

import jakarta.persistence.LockModeType;

public interface PosSessionRepository extends JpaRepository<PosSession, Long> {

	Optional<PosSession> findByBusinessIdAndId(Integer businessId, Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from PosSession s where s.businessId = :businessId and s.id = :id")
	Optional<PosSession> lock(Integer businessId, Long id);

	Optional<PosSession> findFirstByBusinessIdAndBranchIdAndCashierUserIdAndStatus(Integer businessId, Integer branchId,
			Long cashierUserId, String status);

	List<PosSession> findByBusinessIdAndBranchIdOrderByIdDesc(Integer businessId, Integer branchId, Pageable page);
}
