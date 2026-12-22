package com.lylac.erp.accounting.infrastructure;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.accounting.domain.AccountingPeriod;

public interface AccountingPeriodRepository extends JpaRepository<AccountingPeriod, Long> {

	List<AccountingPeriod> findByBusinessIdAndBookIdOrderByStartDateAsc(Integer businessId, Long bookId);

	Optional<AccountingPeriod> findByBusinessIdAndId(Integer businessId, Long id);

	@Query("select p from AccountingPeriod p where p.businessId = :businessId and p.bookId = :bookId "
			+ "and p.startDate <= :day and p.endDate >= :day")
	Optional<AccountingPeriod> covering(Integer businessId, Long bookId, LocalDate day);
}
