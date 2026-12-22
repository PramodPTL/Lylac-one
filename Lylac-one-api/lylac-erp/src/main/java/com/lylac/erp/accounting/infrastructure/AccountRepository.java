package com.lylac.erp.accounting.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.accounting.domain.Account;

public interface AccountRepository extends JpaRepository<Account, Long> {

	List<Account> findByBusinessIdAndBookIdOrderByCodeAsc(Integer businessId, Long bookId);

	Optional<Account> findByBusinessIdAndId(Integer businessId, Long id);

	Optional<Account> findByBusinessIdAndBookIdAndCode(Integer businessId, Long bookId, String code);

	List<Account> findByBusinessIdAndIdIn(Integer businessId, List<Long> ids);
}
