package com.lylac.erp.reports.api;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.reports.application.Report;
import com.lylac.erp.reports.application.ReportExportService;
import com.lylac.erp.reports.application.ReportExporter;
import com.lylac.erp.reports.application.ReportService;
import com.lylac.erp.reports.domain.ReportExport;

/**
 * Operational reports and their files (plan V10.1, V10.2). reports.view opens the reports; each
 * report also needs the permission of what it shows, and files need reports.export.
 */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/reports")
@RequiresFeature(ErpFeatures.REPORTS)
@RequiresErpPermission(ErpPermissions.REPORTS_VIEW)
public class ReportsApi {

	private final ReportService reports;
	private final ReportExportService exports;

	public ReportsApi(ReportService reports, ReportExportService exports) {
		this.reports = reports;
		this.exports = exports;
	}

	public record ExportRequest(String report, String format, LocalDate from, LocalDate to) {
	}

	@GetMapping
	public List<ReportService.Definition> available() {
		return reports.available();
	}

	@GetMapping("/exports")
	@RequiresErpPermission(ErpPermissions.REPORTS_EXPORT)
	public List<ReportExportService.ExportRow> exports() {
		return exports.mine();
	}

	@PostMapping("/exports")
	@RequiresErpPermission(ErpPermissions.REPORTS_EXPORT)
	public ReportExportService.ExportRow requestExport(@RequestBody ExportRequest in) {
		ReportExport e = exports.request(in.report(), in.format(), in.from(), in.to());
		return new ReportExportService.ExportRow(e.getId(), e.getReportKey(), e.getFormat(), e.getDateFrom(), e.getDateTo(),
				e.getStatus(), null, 0, null, e.getRequestedBy(), e.getCreatedAt(), null);
	}

	@GetMapping("/exports/{id}/file")
	@RequiresErpPermission(ErpPermissions.REPORTS_EXPORT)
	@Transactional(readOnly = true)
	public ResponseEntity<byte[]> exportFile(@PathVariable Long id) {
		ReportExport e = exports.download(id);
		return file(new ReportExporter.File(e.getFileName(), e.getContentType(), e.getData()));
	}

	@GetMapping("/{key}")
	public Report run(@PathVariable String key, @RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to) {
		return reports.run(key, from, to);
	}

	@GetMapping("/{key}/export")
	@RequiresErpPermission(ErpPermissions.REPORTS_EXPORT)
	public ResponseEntity<byte[]> export(@PathVariable String key, @RequestParam(defaultValue = "csv") String format,
			@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
		return file(exports.now(key, format, from, to));
	}

	private static ResponseEntity<byte[]> file(ReportExporter.File f) {
		return ResponseEntity.ok().contentType(MediaType.parseMediaType(f.contentType()))
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + f.name())
				.header("X-Content-Type-Options", "nosniff").body(f.data());
	}
}
