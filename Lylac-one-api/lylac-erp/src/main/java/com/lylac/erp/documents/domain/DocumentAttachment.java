package com.lylac.erp.documents.domain;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Table;

/** A file kept with a document, such as the scan of a supplier's bill (plan V9.4): PDF, JPEG or PNG up to 5 MB. */
@Entity
@Table(name = "erp_document_attachment", schema = "lylac_erp")
public class DocumentAttachment extends BranchScopedEntity {

	@Column(name = "document_id", nullable = false, updatable = false)
	private Long documentId;

	@Column(name = "file_name", nullable = false, length = 200, updatable = false)
	private String fileName;

	@Column(name = "content_type", nullable = false, length = 60, updatable = false)
	private String contentType;

	@Column(name = "size_bytes", nullable = false, updatable = false)
	private int sizeBytes;

	@Column(name = "sha256", nullable = false, length = 64, updatable = false)
	private String sha256;

	@Basic(fetch = FetchType.LAZY)
	@Column(name = "data", nullable = false, updatable = false)
	private byte[] data;

	@Column(name = "uploaded_by", length = 100, updatable = false)
	private String uploadedBy;

	public Long getDocumentId() { return documentId; }
	public void setDocumentId(Long v) { this.documentId = v; }
	public String getFileName() { return fileName; }
	public void setFileName(String v) { this.fileName = v; }
	public String getContentType() { return contentType; }
	public void setContentType(String v) { this.contentType = v; }
	public int getSizeBytes() { return sizeBytes; }
	public void setSizeBytes(int v) { this.sizeBytes = v; }
	public String getSha256() { return sha256; }
	public void setSha256(String v) { this.sha256 = v; }
	public byte[] getData() { return data; }
	public void setData(byte[] v) { this.data = v; }
	public String getUploadedBy() { return uploadedBy; }
	public void setUploadedBy(String v) { this.uploadedBy = v; }
}
