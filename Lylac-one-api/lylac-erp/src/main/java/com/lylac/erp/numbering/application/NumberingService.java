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
 * (decision D28), for example "MAIN/JV/2026-27/000042", or a short form for GST documents. The series row is created if missing with
 * an insert that ignores a concurrent duplicate, then locked; all in the caller's transaction, so
 * allocation needs one database connection and numbers have no gaps unless the caller rolls back.
 */
@Service
public class NumberingService {

	/**
	 * Documents a GST invoice rule limits to 16 characters: sales invoices, credit notes, debit notes to
	 * suppliers and expiry returns. Their numbers are short, such as MN1/SI26/000042 (GST fix plan S3);
	 * every other document keeps the long form, such as MAIN/JV/2026-27/000042.
	 */
	public static final java.util.Set<String> GST_DOCUMENTS = java.util.Set.of("SI", "CN", "DN", "XR", "ST", "DC");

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
			String prefix = GST_DOCUMENTS.contains(documentType)
					? organisation.branchShortCode(businessId, branchId) + "/" + documentType + fy.shortLabel() + "/"
					: organisation.branchCode(businessId, branchId) + "/" + documentType + "/" + year + "/";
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
