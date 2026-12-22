package com.lylac.erp.documents.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.lylac.erp.common.domain.BranchScopedEntity;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Table;

/** A business document as it was issued (plan V9.4): its printable content is frozen at issue, so a reprint shows exactly what the customer or supplier got. The PDF is made by a background job. */
@Entity
@Table(name = "erp_document", schema = "lylac_erp")
public class ErpDocument extends BranchScopedEntity {

	public static final String SALES_INVOICE = "SALES_INVOICE";
	public static final String CREDIT_NOTE = "CREDIT_NOTE";
	public static final String PURCHASE_BILL = "PURCHASE_BILL";

	@Column(name = "doc_type", nullable = false, length = 20, updatable = false)
	private String docType;

	@Column(name = "source_type", nullable = false, length = 30, updatable = false)
	private String sourceType;

	@Column(name = "source_id", nullable = false, updatable = false)
	private Long sourceId;

	@Column(name = "number", nullable = false, length = 40, updatable = false)
	private String number;

	@Column(name = "doc_date", nullable = false, updatable = false)
	private LocalDate docDate;

	@Column(name = "party_name", length = 200, updatable = false)
	private String partyName;

	@Column(name = "amount", nullable = false, precision = 18, scale = 2, updatable = false)
	private BigDecimal amount;

	@Column(name = "content", nullable = false, columnDefinition = "text", updatable = false)
	private String content;

	@Column(name = "content_hash", nullable = false, length = 64, updatable = false)
	private String contentHash;

	@Basic(fetch = FetchType.LAZY)
	@Column(name = "pdf")
	private byte[] pdf;

	@Column(name = "pdf_status", nullable = false, length = 10)
	private String pdfStatus = "PENDING";

	@Column(name = "pdf_error", length = 300)
	private String pdfError;

	@Column(name = "print_count", nullable = false)
	private int printCount;

	@Column(name = "issued_by", length = 100, updatable = false)
	private String issuedBy;

	public String getDocType() { return docType; }
	public void setDocType(String v) { this.docType = v; }
	public String getSourceType() { return sourceType; }
	public void setSourceType(String v) { this.sourceType = v; }
	public Long getSourceId() { return sourceId; }
	public void setSourceId(Long v) { this.sourceId = v; }
	public String getNumber() { return number; }
	public void setNumber(String v) { this.number = v; }
	public LocalDate getDocDate() { return docDate; }
	public void setDocDate(LocalDate v) { this.docDate = v; }
	public String getPartyName() { return partyName; }
	public void setPartyName(String v) { this.partyName = v; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal v) { this.amount = v; }
	public String getContent() { return content; }
	public void setContent(String v) { this.content = v; }
	public String getContentHash() { return contentHash; }
	public void setContentHash(String v) { this.contentHash = v; }
	public byte[] getPdf() { return pdf; }
	public void setPdf(byte[] v) { this.pdf = v; }
	public String getPdfStatus() { return pdfStatus; }
	public void setPdfStatus(String v) { this.pdfStatus = v; }
	public String getPdfError() { return pdfError; }
	public void setPdfError(String v) { this.pdfError = v; }
	public int getPrintCount() { return printCount; }
	public void setPrintCount(int v) { this.printCount = v; }
	public String getIssuedBy() { return issuedBy; }
	public void setIssuedBy(String v) { this.issuedBy = v; }
}
