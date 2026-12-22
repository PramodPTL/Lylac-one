package com.lylac.erp.reports.domain;

import java.time.Instant;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Table;

/** A report file made in the background (plan V10.2): CSV, Excel or PDF, kept until it is downloaded or cleared. */
@Entity
@Table(name = "erp_report_export", schema = "lylac_erp")
public class ReportExport extends BranchScopedEntity {

	public static final String PENDING = "PENDING";
	public static final String READY = "READY";
	public static final String FAILED = "FAILED";

	@Column(name = "report_key", nullable = false, length = 40, updatable = false)
	private String reportKey;

	@Column(name = "format", nullable = false, length = 5, updatable = false)
	private String format;

	@Column(name = "date_from", updatable = false)
	private LocalDate dateFrom;

	@Column(name = "date_to", updatable = false)
	private LocalDate dateTo;

	@Column(name = "status", nullable = false, length = 10)
	private String status = "PENDING";

	@Column(name = "file_name", length = 120)
	private String fileName;

	@Column(name = "content_type", length = 100)
	private String contentType;

	@Basic(fetch = FetchType.LAZY)
	@Column(name = "data")
	private byte[] data;

	@Column(name = "row_count", nullable = false)
	private int rowCount;

	@Column(name = "error", length = 300)
	private String error;

	@Column(name = "requested_by", length = 100, updatable = false)
	private String requestedBy;

	@Column(name = "requested_by_id", updatable = false)
	private Long requestedById;

	@Column(name = "finished_at")
	private Instant finishedAt;

	public String getReportKey() { return reportKey; }
	public void setReportKey(String v) { this.reportKey = v; }
	public String getFormat() { return format; }
	public void setFormat(String v) { this.format = v; }
	public LocalDate getDateFrom() { return dateFrom; }
	public void setDateFrom(LocalDate v) { this.dateFrom = v; }
	public LocalDate getDateTo() { return dateTo; }
	public void setDateTo(LocalDate v) { this.dateTo = v; }
	public String getStatus() { return status; }
	public void setStatus(String v) { this.status = v; }
	public String getFileName() { return fileName; }
	public void setFileName(String v) { this.fileName = v; }
	public String getContentType() { return contentType; }
	public void setContentType(String v) { this.contentType = v; }
	public byte[] getData() { return data; }
	public void setData(byte[] v) { this.data = v; }
	public int getRowCount() { return rowCount; }
	public void setRowCount(int v) { this.rowCount = v; }
	public String getError() { return error; }
	public void setError(String v) { this.error = v; }
	public String getRequestedBy() { return requestedBy; }
	public void setRequestedBy(String v) { this.requestedBy = v; }
	public Long getRequestedById() { return requestedById; }
	public void setRequestedById(Long v) { this.requestedById = v; }
	public Instant getFinishedAt() { return finishedAt; }
	public void setFinishedAt(Instant v) { this.finishedAt = v; }
}
