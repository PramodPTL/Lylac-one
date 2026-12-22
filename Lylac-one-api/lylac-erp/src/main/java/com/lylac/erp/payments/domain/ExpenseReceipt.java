package com.lylac.erp.payments.domain;

import com.lylac.erp.common.domain.BusinessScopedEntity;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Table;

/** The scanned bill or receipt of an expense, kept in the database and served only to signed-in staff of the business. */
@Entity
@Table(name = "erp_expense_receipt", schema = "lylac_erp")
public class ExpenseReceipt extends BusinessScopedEntity {

	@Column(name = "expense_id", nullable = false, updatable = false)
	private Long expenseId;

	@Column(name = "file_name", nullable = false, length = 160, updatable = false)
	private String fileName;

	@Column(name = "content_type", nullable = false, length = 60, updatable = false)
	private String contentType;

	@Column(name = "size_bytes", nullable = false, updatable = false)
	private int sizeBytes;

	@Column(name = "sha256", nullable = false, length = 64, updatable = false)
	private String sha256;

	@Basic(fetch = FetchType.LAZY)
	@Column(name = "content", nullable = false, updatable = false)
	private byte[] content;

	public Long getExpenseId() { return expenseId; }
	public void setExpenseId(Long v) { this.expenseId = v; }
	public String getFileName() { return fileName; }
	public void setFileName(String v) { this.fileName = v; }
	public String getContentType() { return contentType; }
	public void setContentType(String v) { this.contentType = v; }
	public int getSizeBytes() { return sizeBytes; }
	public void setSizeBytes(int v) { this.sizeBytes = v; }
	public String getSha256() { return sha256; }
	public void setSha256(String v) { this.sha256 = v; }
	public byte[] getContent() { return content; }
	public void setContent(byte[] v) { this.content = v; }
}
