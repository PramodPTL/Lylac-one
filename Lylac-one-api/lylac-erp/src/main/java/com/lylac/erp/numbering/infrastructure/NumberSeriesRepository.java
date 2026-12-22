package com.lylac.erp.numbering.infrastructure;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.numbering.domain.NumberSeries;

import jakarta.persistence.LockModeType;

public interface NumberSeriesRepository extends JpaRepository<NumberSeries, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from NumberSeries s where s.businessId = :businessId and s.branchId = :branchId "
			+ "and s.documentType = :documentType and s.financialYear = :financialYear")
	Optional<NumberSeries> lockSeries(Integer businessId, Integer branchId, String documentType, String financialYear);

	/**
	 * Creates the series unless it exists. A second transaction inserting the same series waits for
	 * the first to commit, then inserts nothing (PostgreSQL ON CONFLICT; ERP data needs PostgreSQL, decision D16).
	 */
	@Modifying
	@Query(value = "insert into lylac_erp.erp_number_series (business_id, branch_id, created_at, document_type, "
			+ "financial_year, prefix, next_value) values (:businessId, :branchId, current_timestamp, :documentType, "
			+ ":financialYear, :prefix, 1) on conflict (business_id, branch_id, document_type, financial_year) "
			+ "do nothing", nativeQuery = true)
	int insertIfMissing(Integer businessId, Integer branchId, String documentType, String financialYear, String prefix);
}
