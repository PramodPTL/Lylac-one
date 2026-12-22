package com.lylac.erp.accounting.infrastructure;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.accounting.domain.AccountingBook;

public interface AccountingBookRepository extends JpaRepository<AccountingBook, Long> {

	Optional<AccountingBook> findByBusinessId(Integer businessId);
}
