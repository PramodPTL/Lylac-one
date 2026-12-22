package com.lylac.erp.payments.infrastructure;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

import com.lylac.erp.common.tenant.PlatformQuery;
import com.lylac.erp.payments.domain.RecurringExpense;

public interface RecurringExpenseRepository extends JpaRepository<RecurringExpense, Long> {

	Optional<RecurringExpense> findByBusinessIdAndId(Integer businessId, Long id);

	List<RecurringExpense> findByBusinessIdOrderByIdAsc(Integer businessId);

	/** Every business's due recurring expenses: read by the daily job, which then works per business. */
	@PlatformQuery("the recurring expense job runs for every business")
	@Query("select r from RecurringExpense r where r.active = true and r.nextDate <= :day order by r.id")
	List<RecurringExpense> dueOn(LocalDate day, Pageable page);
}
