package com.lylac.erp.reports.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lylac.erp.audit.application.AuditService;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.common.error.ErpException;
import com.lylac.erp.jobs.application.JobService;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.reports.domain.ReportExport;
import com.lylac.erp.reports.infrastructure.ReportExportRepository;

/**
 * Report files (plan V10.2). A small report downloads at once; any report can be made in the
 * background, and must be when it is larger than {@link #DIRECT_ROWS} rows. A background file is
 * kept for the person who asked for it and made under a system context for their branch.
 */
@Service
public class ReportExportService {

	public static final String JOB = "REPORT_EXPORT";
	public static final int DIRECT_ROWS = 5000;

	public record ExportRow(Long id, String reportKey, String format, LocalDate from, LocalDate to, String status,
			String fileName, int rowCount, String error, String requestedBy, Instant createdAt, Instant finishedAt) {
	}

	private final ReportService reports;
	private final ReportExportRepository exports;
	private final JobService jobs;
	private final OrganisationService organisation;
	private final AuditService audit;

	public ReportExportService(ReportService reports, ReportExportRepository exports, JobService jobs,
			OrganisationService organisation, AuditService audit) {
		this.reports = reports;
		this.exports = exports;
		this.jobs = jobs;
		this.organisation = organisation;
		this.audit = audit;
	}

	/** Makes the file now; refused for large reports, which go to the background. */
	@Transactional(readOnly = true)
	public ReportExporter.File now(String key, String format, LocalDate from, LocalDate to) {
		Report r = reports.run(key, from, to);
		if (r.rows().size() > DIRECT_ROWS) {
			throw ErpException.conflict("TOO_LARGE", "This report has " + r.rows().size()
					+ " rows; make it in the background and download it when it is ready");
		}
		return file(r, format);
	}

	@Transactional
	public ReportExport request(String key, String format, LocalDate from, LocalDate to) {
		ErpContext c = ErpContextHolder.current();
		ReportService.Definition d = ReportService.definition(key);
		if (!c.has(d.permission())) {
			throw ErpException.forbidden("You may not run the " + d.title().toLowerCase() + " report");
		}
		if (!List.of("csv", "xlsx", "pdf").contains(format == null ? "" : format.toLowerCase())) {
			throw ErpException.invalid("Format must be csv, xlsx or pdf");
		}
		ReportExport e = new ReportExport();
		e.setBusinessId(c.businessId());
		e.setBranchId(c.branchId());
		e.setReportKey(d.key());
		e.setFormat(format.toLowerCase());
		e.setDateFrom(from);
		e.setDateTo(to);
		e.setStatus(ReportExport.PENDING);
		e.setRequestedBy(c.userName());
		e.setRequestedById(c.userId());
		e = exports.save(e);
		jobs.enqueue(JOB, String.valueOf(e.getId()), "report-export:" + e.getId(), c.businessId(), null);
		audit.record("ReportExport", e.getId(), "REQUEST", null, Map.of("report", d.key(), "format", e.getFormat()));
		return e;
	}

	/** Run by the job, in a system context for the export's business. */
	@Transactional
	public String make(Long id) {
		ErpContext job = ErpContextHolder.current();
		ReportExport e = exports.findByBusinessIdAndId(job.businessId(), id)
				.orElseThrow(() -> new IllegalStateException("No export " + id));
		if (!ReportExport.PENDING.equals(e.getStatus())) {
			return "Export " + id + " already " + e.getStatus();
		}
		try {
			ReportExporter.File f = ErpContextHolder.callAs(ErpContext.system(e.getBusinessId(), e.getBranchId()), () -> {
				Report r = reports.run(e.getReportKey(), e.getDateFrom(), e.getDateTo());
				e.setRowCount(r.rows().size());
				return file(r, e.getFormat());
			});
			e.setFileName(f.name());
			e.setContentType(f.contentType());
			e.setData(f.data());
			e.setStatus(ReportExport.READY);
		} catch (RuntimeException ex) {
			e.setStatus(ReportExport.FAILED);
			String m = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
			e.setError(m.substring(0, Math.min(300, m.length())));
		}
		e.setFinishedAt(Instant.now());
		return "Export " + id + " " + e.getStatus();
	}

	@Transactional(readOnly = true)
	public List<ExportRow> mine() {
		ErpContext c = ErpContextHolder.current();
		return exports.list(c.businessId(), c.branchId(), c.userId(), PageRequest.of(0, 50)).stream()
				.map(r -> new ExportRow((Long) r[0], (String) r[1], (String) r[2], (LocalDate) r[3], (LocalDate) r[4],
						(String) r[5], (String) r[6], (Integer) r[7], (String) r[8], (String) r[9], (Instant) r[10],
						(Instant) r[11]))
				.toList();
	}

	/** The finished file, for the person who asked for it only. */
	@Transactional(readOnly = true)
	public ReportExport download(Long id) {
		ErpContext c = ErpContextHolder.current();
		ReportExport e = exports.findByBusinessIdAndId(c.businessId(), id)
				.filter(x -> c.canActIn(x.getBranchId()) && x.getRequestedById() != null && x.getRequestedById().equals(c.userId()))
				.orElseThrow(() -> ErpException.notFound("Report file"));
		if (!ReportExport.READY.equals(e.getStatus())) {
			throw ErpException.conflict("NOT_READY", "The file is " + e.getStatus().toLowerCase());
		}
		return e;
	}

	private ReportExporter.File file(Report r, String format) {
		ErpContext c = ErpContextHolder.current();
		BusinessSettings s = organisation.requireSettings(c.businessId());
		String branch = c.branchId() == null ? null : organisation.branch(c.businessId(), c.branchId()).getName();
		return ReportExporter.write(r, format, s.getLegalName() == null ? (branch == null ? "" : branch) : s.getLegalName(), branch);
	}
}
