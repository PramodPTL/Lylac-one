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

import com.lylac.erp.payments.domain.Expense;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

	Optional<Expense> findByBusinessIdAndId(Integer businessId, Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from Expense e where e.businessId = :businessId and e.id = :id")
	Optional<Expense> lock(Integer businessId, Long id);

	Optional<Expense> findByBusinessIdAndIdempotencyKey(Integer businessId, String idempotencyKey);

	@Query("select e from Expense e where e.businessId = :businessId and e.branchId = :branchId "
			+ "and e.expenseDate between :from and :to order by e.expenseDate desc, e.id desc")
	List<Expense> list(Integer businessId, Integer branchId, LocalDate from, LocalDate to, Pageable page);

	/** One page of a branch's expenses of the dates; the order comes from {@code page} (ADR 0050). */
	@Query("select e from Expense e where e.businessId = :businessId and e.branchId = :branchId "
			+ "and (:categoryId is null or e.categoryId = :categoryId) "
			+ "and (:q is null or lower(e.payee) like :q or lower(e.description) like :q or lower(e.number) like :q) "
			+ "and e.expenseDate between :from and :to")
	org.springframework.data.domain.Page<Expense> page(Integer businessId, Integer branchId, Long categoryId, String q,
			LocalDate from, LocalDate to, Pageable page);
}
