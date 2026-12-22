package com.lylac.erp.imports.domain;

import java.time.Instant;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** One file of data brought in from another system (plan V9.5): checked row by row first (a dry run that changes nothing), then committed as a whole or not at all. */
@Entity
@Table(name = "erp_import_job", schema = "lylac_erp")
public class ImportJob extends BranchScopedEntity {

	public static final String PRODUCTS = "PRODUCTS";
	public static final String CUSTOMERS = "CUSTOMERS";
	public static final String SUPPLIERS = "SUPPLIERS";
	public static final String OPENING_STOCK = "OPENING_STOCK";
	public static final String OPENING_BALANCES = "OPENING_BALANCES";
	public static final String VALID = "VALID";
	public static final String INVALID = "INVALID";
	public static final String COMMITTED = "COMMITTED";

	@Column(name = "kind", nullable = false, length = 20, updatable = false)
	private String kind;

	@Column(name = "file_name", length = 200)
	private String fileName;

	@Column(name = "content", nullable = false, columnDefinition = "text", updatable = false)
	private String content;

	@Column(name = "status", nullable = false, length = 12)
	private String status = "INVALID";

	@Column(name = "row_count", nullable = false)
	private int rowCount;

	@Column(name = "error_count", nullable = false)
	private int errorCount;

	@Column(name = "errors", columnDefinition = "text")
	private String errors;

	@Column(name = "result", columnDefinition = "text")
	private String result;

	@Column(name = "created_by", length = 100, updatable = false)
	private String createdBy;

	@Column(name = "committed_at")
	private Instant committedAt;

	@Column(name = "committed_by", length = 100)
	private String committedBy;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public String getKind() { return kind; }
	public void setKind(String v) { this.kind = v; }
	public String getFileName() { return fileName; }
	public void setFileName(String v) { this.fileName = v; }
	public String getContent() { return content; }
	public void setContent(String v) { this.content = v; }
	public String getStatus() { return status; }
	public void setStatus(String v) { this.status = v; }
	public int getRowCount() { return rowCount; }
	public void setRowCount(int v) { this.rowCount = v; }
	public int getErrorCount() { return errorCount; }
	public void setErrorCount(int v) { this.errorCount = v; }
	public String getErrors() { return errors; }
	public void setErrors(String v) { this.errors = v; }
	public String getResult() { return result; }
	public void setResult(String v) { this.result = v; }
	public String getCreatedBy() { return createdBy; }
	public void setCreatedBy(String v) { this.createdBy = v; }
	public Instant getCommittedAt() { return committedAt; }
	public void setCommittedAt(Instant v) { this.committedAt = v; }
	public String getCommittedBy() { return committedBy; }
	public void setCommittedBy(String v) { this.committedBy = v; }
	public long getVersion() { return version; }
}
