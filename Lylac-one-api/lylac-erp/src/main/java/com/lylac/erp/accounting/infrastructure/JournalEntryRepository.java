package com.lylac.erp.accounting.infrastructure;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.accounting.domain.JournalEntry;

import jakarta.persistence.LockModeType;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {

	Optional<JournalEntry> findByBusinessIdAndId(Integer businessId, Long id);

	Optional<JournalEntry> findByBusinessIdAndSourceKey(Integer businessId, String sourceKey);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from JournalEntry e where e.businessId = :businessId and e.id = :id")
	Optional<JournalEntry> lock(Integer businessId, Long id);

	@Query("select e from JournalEntry e where e.businessId = :businessId "
			+ "and (:branchId is null or e.branchId = :branchId) "
			+ "and (:sourceType is null or e.sourceType = :sourceType) "
			+ "and e.entryDate between :from and :to order by e.entryDate desc, e.id desc")
	List<JournalEntry> list(Integer businessId, Integer branchId, String sourceType, LocalDate from, LocalDate to,
			Pageable page);

	List<JournalEntry> findByBusinessIdAndSourceTypeAndSourceIdOrderByIdAsc(Integer businessId, String sourceType,
			Long sourceId);
}
