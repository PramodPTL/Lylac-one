package com.lylac.erp.numbering.application;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.domain.FinancialYear;
import com.lylac.erp.numbering.domain.NumberSeries;
import com.lylac.erp.numbering.infrastructure.NumberSeriesRepository;
import com.lylac.erp.organisation.application.OrganisationService;

/**
 * Document numbers per branch, document type and financial year, prefixed with the branch code
 * (decision D28), for example "MAIN/SI/2026-27/000042". The series row is created if missing with
 * an insert that ignores a concurrent duplicate, then locked; all in the caller's transaction, so
 * allocation needs one database connection and numbers have no gaps unless the caller rolls back.
 */
@Service
public class NumberingService {

	private final NumberSeriesRepository series;
	private final OrganisationService organisation;

	public NumberingService(NumberSeriesRepository series, OrganisationService organisation) {
		this.series = series;
		this.organisation = organisation;
	}

	/** Next number in the current context's branch for the given document type. */
	@Transactional(propagation = Propagation.MANDATORY)
	public String next(String documentType, LocalDate documentDate) {
		ErpContext context = ErpContextHolder.current();
		return next(context.businessId(), context.branchId(), documentType, documentDate);
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public String next(Integer businessId, Integer branchId, String documentType, LocalDate documentDate) {
		FinancialYear fy = organisation.financialYear(businessId, documentDate);
		String year = fy.label();
		if (businessId == com.lylac.erp.common.context.ErpContext.PLATFORM_BUSINESS) {
			// The platform book's numbers live under the platform store (the marketplace store, never a
			// pharmacy business), with their own document type, so the store reference holds.
			return platform(branchId, documentType, year);
		}
		NumberSeries s = series.lockSeries(businessId, branchId, documentType, year).orElse(null);
		if (s == null) {
			String prefix = organisation.branchCode(businessId, branchId) + "/" + documentType + "/" + year + "/";
			series.insertIfMissing(businessId, branchId, documentType, year, prefix);
			s = series.lockSeries(businessId, branchId, documentType, year)
					.orElseThrow(() -> new IllegalStateException("Number series was not created"));
		}
		return s.getPrefix() + String.format("%06d", s.take());
	}

	private String platform(Integer platformStoreId, String documentType, String year) {
		String type = "PLATFORM_" + documentType;
		NumberSeries s = series.lockSeries(platformStoreId, platformStoreId, type, year).orElse(null);
		if (s == null) {
			series.insertIfMissing(platformStoreId, platformStoreId, type, year, "PLATFORM/" + documentType + "/" + year + "/");
			s = series.lockSeries(platformStoreId, platformStoreId, type, year)
					.orElseThrow(() -> new IllegalStateException("Number series was not created"));
		}
		return s.getPrefix() + String.format("%06d", s.take());
	}
}
