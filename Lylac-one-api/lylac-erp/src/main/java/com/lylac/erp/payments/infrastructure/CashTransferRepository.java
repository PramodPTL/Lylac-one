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

import com.lylac.erp.payments.domain.CashTransfer;

public interface CashTransferRepository extends JpaRepository<CashTransfer, Long> {

	@Query("select t from CashTransfer t where t.businessId = :businessId order by t.transferDate desc, t.id desc")
	List<CashTransfer> recent(Integer businessId, Pageable page);

	/** One page of the business's transfers; the order comes from {@code page} (ADR 0050). */
	@Query("select t from CashTransfer t where t.businessId = :businessId")
	org.springframework.data.domain.Page<CashTransfer> page(Integer businessId, Pageable page);
}
