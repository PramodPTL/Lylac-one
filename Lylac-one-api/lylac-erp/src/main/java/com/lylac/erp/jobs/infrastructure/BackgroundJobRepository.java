package com.lylac.erp.jobs.infrastructure;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

import com.lylac.erp.jobs.domain.BackgroundJob;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;

public interface BackgroundJobRepository extends JpaRepository<BackgroundJob, Long> {

	Optional<BackgroundJob> findByIdempotencyKey(String idempotencyKey);

	/** Due jobs, locked; rows another worker holds are skipped (SKIP LOCKED on PostgreSQL). */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
	@Query("select j from BackgroundJob j where j.status = com.lylac.erp.jobs.domain.JobStatus.PENDING "
			+ "and j.nextRunAt <= :now order by j.nextRunAt, j.id")
	List<BackgroundJob> lockDue(Instant now, Pageable page);

	List<BackgroundJob> findByBusinessIdOrderByIdDesc(Integer businessId, Pageable page);

	/** One page of the business's jobs; the order comes from {@code page} (ADR 0050). */
	org.springframework.data.domain.Page<BackgroundJob> findByBusinessId(Integer businessId, Pageable page);
}
