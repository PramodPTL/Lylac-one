package com.lylac.erp.reports.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.lylac.erp.reports.domain.ReportExport;

public interface ReportExportRepository extends JpaRepository<ReportExport, Long> {

	Optional<ReportExport> findByBusinessIdAndId(Integer businessId, Long id);

	@Query("select e.id, e.reportKey, e.format, e.dateFrom, e.dateTo, e.status, e.fileName, e.rowCount, e.error, "
			+ "e.requestedBy, e.createdAt, e.finishedAt from ReportExport e "
			+ "where e.businessId = :businessId and e.branchId = :branchId and e.requestedById = :userId order by e.id desc")
	List<Object[]> list(Integer businessId, Integer branchId, Long userId, Pageable page);
}
