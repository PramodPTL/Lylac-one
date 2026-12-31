package com.lylac.erp.purchasing.domain;

import java.time.LocalDate;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** A GSTR-2B file uploaded for one GSTIN and month (GST fix plan B4 matching). */
@Entity
@Table(name = "erp_gstr2b_import", schema = "lylac_erp")
public class Gstr2bImport extends BusinessScopedEntity {

	@Column(name = "registration_id", nullable = false, updatable = false)
	private Long registrationId;

	@Column(name = "period", nullable = false, updatable = false)
	private LocalDate period;

	@Column(name = "file_name", length = 200)
	private String fileName;

	@Column(name = "uploaded_by")
	private Long uploadedBy;

	@Column(name = "line_count", nullable = false)
	private int lineCount;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public Long getRegistrationId() { return registrationId; }
	public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
	public LocalDate getPeriod() { return period; }
	public void setPeriod(LocalDate period) { this.period = period; }
	public String getFileName() { return fileName; }
	public void setFileName(String fileName) { this.fileName = fileName; }
	public Long getUploadedBy() { return uploadedBy; }
	public void setUploadedBy(Long uploadedBy) { this.uploadedBy = uploadedBy; }
	public int getLineCount() { return lineCount; }
	public void setLineCount(int lineCount) { this.lineCount = lineCount; }
}
