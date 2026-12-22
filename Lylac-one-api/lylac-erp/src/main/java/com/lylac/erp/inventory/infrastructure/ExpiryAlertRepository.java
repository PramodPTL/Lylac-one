package com.lylac.erp.inventory.infrastructure;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.inventory.domain.ExpiryAlert;

public interface ExpiryAlertRepository extends JpaRepository<ExpiryAlert, Long> {

	Optional<ExpiryAlert> findByBusinessIdAndBranchIdAndScanDate(Integer businessId, Integer branchId, LocalDate scanDate);

	List<ExpiryAlert> findByBusinessIdAndBranchIdOrderByScanDateDesc(Integer businessId, Integer branchId, Pageable page);
}
