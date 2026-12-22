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

import com.lylac.erp.payments.domain.ExpenseCategory;

public interface ExpenseCategoryRepository extends JpaRepository<ExpenseCategory, Long> {

	Optional<ExpenseCategory> findByBusinessIdAndId(Integer businessId, Long id);

	List<ExpenseCategory> findByBusinessIdOrderByNameAsc(Integer businessId);
}
