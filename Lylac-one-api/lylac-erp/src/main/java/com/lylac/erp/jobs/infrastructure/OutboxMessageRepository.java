package com.lylac.erp.jobs.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

import com.lylac.erp.jobs.domain.OutboxMessage;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;

public interface OutboxMessageRepository extends JpaRepository<OutboxMessage, Long> {

	Optional<OutboxMessage> findByIdempotencyKey(String idempotencyKey);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
	@Query("select m from OutboxMessage m where m.status = 'PENDING' order by m.id")
	List<OutboxMessage> lockPending(Pageable page);

	List<OutboxMessage> findByBusinessIdOrderByIdDesc(Integer businessId, Pageable page);
}
