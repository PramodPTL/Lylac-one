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

import com.lylac.erp.payments.domain.ExpenseReceipt;

public interface ExpenseReceiptRepository extends JpaRepository<ExpenseReceipt, Long> {

	Optional<ExpenseReceipt> findByBusinessIdAndExpenseId(Integer businessId, Long expenseId);
}
