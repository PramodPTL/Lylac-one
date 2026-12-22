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

import com.lylac.erp.payments.domain.CashBankAccount;

public interface CashBankAccountRepository extends JpaRepository<CashBankAccount, Long> {

	Optional<CashBankAccount> findByBusinessIdAndId(Integer businessId, Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from CashBankAccount a where a.businessId = :businessId and a.id = :id")
	Optional<CashBankAccount> lock(Integer businessId, Long id);

	List<CashBankAccount> findByBusinessIdOrderByIdAsc(Integer businessId);

	Optional<CashBankAccount> findFirstByBusinessIdAndAccountId(Integer businessId, Long accountId);

	boolean existsByBusinessIdAndNameIgnoreCase(Integer businessId, String name);
}
